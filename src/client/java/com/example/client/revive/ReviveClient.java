package com.example.client.revive;

import com.example.EvolvingThreats;
import com.example.client.mixin.MinecraftReviveAccessor;
import com.example.revive.BodyPayload;
import com.example.revive.PlayerRevive;
import com.example.revive.RevivePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Client side of revive: the bottom-of-screen HUD (not a Screen, so Esc still opens the menu),
 * locking the keys while downed or raising, and which bodies are lying down (drawn by a mixin).
 * The server enforces the same rules on its own; this only keeps the screen in step with them.
 */
public final class ReviveClient {

	// ===================== SETTINGS (screen layout) =====================

	// How close (blocks) to a body the "how to raise" text appears. Bigger = seen from farther.
	private static final double HINT_RANGE = 4.0;
	// Distance from the bottom of the screen to the top of the bar. Bigger = higher above the hotbar.
	private static final int BAR_FROM_BOTTOM = 82;
	// Text size of "You are down" and of "You cannot act" under it. 1.0 = normal game text.
	// Steps of 0.25 stay sharp at large GUI scales.
	private static final float DOWNED_TITLE_SCALE = 1.5f;
	private static final float DOWNED_SUBTITLE_SCALE = 0.75f;
	// Bar size in screen pixels.
	private static final int BAR_WIDTH = 150;
	private static final int BAR_HEIGHT = 10;
	// Colors as 0xAARRGGBB.
	private static final int COLOR_BAR_BACK = 0xC0000000;
	private static final int COLOR_REVIVE = 0xFF55DD55;
	private static final int COLOR_TIME = 0xFFDD4444;
	private static final int COLOR_NEXT_BUTTON = 0xFFFFCC33;
	// Dark veil over the world while downed. First two digits = darkness: 00 none, FF black.
	private static final int COLOR_DOWNED_DIM = 0xA0000000;
	private static final int COLOR_TEXT = 0xFFFFFFFF;
	private static final int COLOR_TEXT_DIM = 0xFFCCCCCC;

	// ====================================================================

	private static boolean downed;
	private static int remainingTicks;
	private static int totalTicks;
	private static boolean paused;
	private static int clicks;
	private static int clicksNeeded = PlayerRevive.CLICKS_NEEDED;
	private static boolean reviving;
	private static boolean nextIsLeft;
	// Hotbar slot to keep while locked (mouse wheel would change it otherwise).
	private static int lockedSlot = -1;

	// Entity ids of every body that is lying down, from BodyPayload.
	private static final Set<Integer> BODY_IDS = new HashSet<>();
	// Render states of bodies that must be drawn lying down this frame. Weak, so old frames are freed.
	private static final Set<LivingEntityRenderState> LYING_STATES =
			Collections.newSetFromMap(new WeakHashMap<>());

	private ReviveClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(RevivePayload.TYPE, (payload, context) ->
				context.client().execute(() -> apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(BodyPayload.TYPE, (payload, context) ->
				context.client().execute(() -> setBody(payload)));
		// Leaving a world must not leave the keys locked in the next one.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			apply(RevivePayload.cleared());
			BODY_IDS.clear();
		});
		ClientTickEvents.START_CLIENT_TICK.register(ReviveClient::lockControls);
		registerClicks();
		PlayerRevive.clientBodies = BODY_IDS::contains;
		// Order matters: the veil covers the world, hotbar and hearts, and the revive text is drawn over it.
		HudElementRegistry.addLast(EvolvingThreats.id("revive_dim"), ReviveClient::drawDim);
		HudElementRegistry.addLast(EvolvingThreats.id("revive_downed"), ReviveClient::drawDownedHud);
		HudElementRegistry.addLast(EvolvingThreats.id("revive_progress"), ReviveClient::drawHelperHud);
	}

	/**
	 * SUCCESS on a body sends the click to the server and does nothing else on this side.
	 * FAIL while locked means the action never happens.
	 */
	private static void registerClicks() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				level.isClientSide() ? clickResult(entity) : InteractionResult.PASS);
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				level.isClientSide() ? clickResult(entity) : InteractionResult.PASS);
		UseItemCallback.EVENT.register((player, level, hand) ->
				level.isClientSide() ? lockResult() : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				level.isClientSide() ? lockResult() : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				level.isClientSide() ? lockResult() : InteractionResult.PASS);
	}

	private static InteractionResult clickResult(Entity entity) {
		return BODY_IDS.contains(entity.getId()) ? InteractionResult.SUCCESS : lockResult();
	}

	private static InteractionResult lockResult() {
		return isLocalLocked() ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** Downed or raising: no movement (KeyboardInputReviveMixin), no inventory, no slot change. */
	public static boolean isLocalLocked() {
		return downed || reviving;
	}

	/** Downed only: used to freeze the mouse. */
	public static boolean isLocalDowned() {
		return downed;
	}

	private static void lockControls(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null || !isLocalLocked()) {
			lockedSlot = -1;
			return;
		}
		if (lockedSlot < 0) {
			lockedSlot = player.getInventory().getSelectedSlot();
		}
		// No walking, jumping or sliding. The keys are also released here, on top of the input mixin.
		Options options = minecraft.options;
		for (KeyMapping key : new KeyMapping[] {options.keyUp, options.keyDown, options.keyLeft,
				options.keyRight, options.keyJump, options.keyShift, options.keySprint}) {
			key.setDown(false);
		}
		player.setDeltaMovement(new Vec3(0.0, Math.min(0.0, player.getDeltaMovement().y), 0.0));
		player.getInventory().setSelectedSlot(lockedSlot);

		// Eat the key presses before the game reads them. Esc and chat are not touched.
		swallow(minecraft.options.keyInventory);
		swallow(minecraft.options.keyDrop);
		swallow(minecraft.options.keySwapOffhand);
		swallow(minecraft.options.keyPickItem);
		for (KeyMapping key : minecraft.options.keyHotbarSlots) {
			swallow(key);
		}
		// Lying unconscious: no arm swinging and no camera switching (F5) either.
		// The mouse itself is frozen by MouseHandlerReviveMixin.
		if (downed) {
			swallow(minecraft.options.keyAttack);
			swallow(minecraft.options.keyUse);
			swallow(minecraft.options.keyTogglePerspective);
			minecraft.options.keyAttack.setDown(false);
			minecraft.options.keyUse.setDown(false);
		}

		if (reviving) {
			// A click that misses the body must not block the next left click for half a second.
			minecraft.missTime = 0;
			// Every right click must be a real press: holding the button does not repeat it.
			((MinecraftReviveAccessor) minecraft).evolvingthreats$setRightClickDelay(4);
		}
	}

	private static void swallow(KeyMapping key) {
		while (key.consumeClick()) {
			// Nothing: the press is thrown away.
		}
	}

	private static void apply(RevivePayload payload) {
		downed = payload.downed();
		remainingTicks = payload.remainingTicks();
		totalTicks = payload.totalTicks();
		paused = payload.paused();
		clicks = payload.clicks();
		clicksNeeded = payload.clicksNeeded();
		reviving = payload.reviving();
		nextIsLeft = payload.nextIsLeft();
	}

	private static void setBody(BodyPayload payload) {
		if (payload.downed()) {
			BODY_IDS.add(payload.entityId());
		} else {
			BODY_IDS.remove(payload.entityId());
		}
	}

	/** Called by the render mixin: is this entity a body that lies down? */
	public static boolean isLyingBody(int entityId) {
		return BODY_IDS.contains(entityId);
	}

	/** Called by the render mixin after the state is filled for a lying body. */
	public static void markLying(LivingEntityRenderState state) {
		LYING_STATES.add(state);
	}

	/** Called by the render mixin when it rotates the model. */
	public static boolean isLying(LivingEntityRenderState state) {
		return LYING_STATES.contains(state);
	}

	/** Called by the render mixin for a player who stands. */
	public static void unmarkLying(LivingEntityRenderState state) {
		LYING_STATES.remove(state);
	}

	private static void drawDim(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		if (downed) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), COLOR_DOWNED_DIM);
		}
	}

	private static void drawDownedHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!downed || minecraft.player == null) {
			return;
		}
		int cx = minecraft.getWindow().getGuiScaledWidth() / 2;
		int cy = minecraft.getWindow().getGuiScaledHeight() / 2;
		int barY = minecraft.getWindow().getGuiScaledHeight() - BAR_FROM_BOTTOM;
		int seconds = Math.max(0, (remainingTicks + 19) / 20);

		drawScaledText(graphics, minecraft, Component.translatable("revive.evolving-threats.downed.title"),
				cx, cy - 30, DOWNED_TITLE_SCALE, 0xFFFF5555);
		drawScaledText(graphics, minecraft, Component.translatable("revive.evolving-threats.downed.wait"),
				cx, cy - 16, DOWNED_SUBTITLE_SCALE, COLOR_TEXT_DIM);

		// Bar: time left, or the raise progress while someone is working on you.
		if (paused) {
			graphics.centeredText(minecraft.font, Component.translatable("revive.evolving-threats.downed.paused"),
					cx, barY - 12, COLOR_TEXT_DIM);
			drawBar(graphics, minecraft, cx, barY, (float) clicks / Math.max(1, clicksNeeded), COLOR_REVIVE,
					Component.translatable("revive.evolving-threats.progress", clicks, clicksNeeded));
		} else {
			drawBar(graphics, minecraft, cx, barY, (float) remainingTicks / Math.max(1, totalTicks), COLOR_TIME,
					Component.translatable("revive.evolving-threats.downed.timer", seconds));
		}
	}

	/** Centred text of another size. It stays centred on the same spot as normal text at height y. */
	private static void drawScaledText(GuiGraphicsExtractor graphics, Minecraft minecraft, Component text,
			int cx, int y, float scale, int color) {
		graphics.pose().pushMatrix();
		// 4 is half the height of a text line: scale around the middle of the line, not its top.
		graphics.pose().translate(cx, y + 4);
		graphics.pose().scale(scale, scale);
		graphics.centeredText(minecraft.font, text, 0, -4, color);
		graphics.pose().popMatrix();
	}

	private static void drawHelperHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (downed || minecraft.player == null || minecraft.level == null) {
			return;
		}
		int cx = minecraft.getWindow().getGuiScaledWidth() / 2;
		int barY = minecraft.getWindow().getGuiScaledHeight() - BAR_FROM_BOTTOM;

		if (!reviving) {
			if (nearBody(minecraft)) {
				drawHowTo(graphics, minecraft, cx, barY);
			}
			return;
		}

		graphics.centeredText(minecraft.font,
				Component.translatable("revive.evolving-threats.hint.next", button(nextIsLeft)),
				cx, barY - 12, COLOR_NEXT_BUTTON);
		drawBar(graphics, minecraft, cx, barY, (float) clicks / Math.max(1, clicksNeeded), COLOR_REVIVE,
				Component.translatable("revive.evolving-threats.progress", clicks, clicksNeeded));
		// Two button boxes beside the bar, like on a mouse. The one to press next is lit.
		drawButton(graphics, minecraft, cx - BAR_WIDTH / 2 - 18, barY, true);
		drawButton(graphics, minecraft, cx + BAR_WIDTH / 2 + 18, barY, false);
	}

	/** Text above the hotbar before the raise starts, so the helper knows what to do. */
	private static void drawHowTo(GuiGraphicsExtractor graphics, Minecraft minecraft, int cx, int barY) {
		graphics.centeredText(minecraft.font,
				Component.translatable("revive.evolving-threats.hint.how",
						button(PlayerRevive.FIRST_BUTTON_IS_LEFT), button(!PlayerRevive.FIRST_BUTTON_IS_LEFT)),
				cx, barY - 12, COLOR_TEXT);
		// A spear turns a left click into a stab that never reaches the body.
		boolean spear = minecraft.player.getMainHandItem().has(DataComponents.PIERCING_WEAPON);
		graphics.centeredText(minecraft.font, spear
						? Component.translatable("revive.evolving-threats.hint.spear")
						: Component.translatable("revive.evolving-threats.hint.start",
								button(PlayerRevive.FIRST_BUTTON_IS_LEFT)),
				cx, barY, spear ? COLOR_NEXT_BUTTON : COLOR_TEXT_DIM);
	}

	private static boolean nearBody(Minecraft minecraft) {
		for (int id : BODY_IDS) {
			Entity body = minecraft.level.getEntity(id);
			if (body != null && body != minecraft.player && body.distanceTo(minecraft.player) <= HINT_RANGE) {
				return true;
			}
		}
		return false;
	}

	private static Component button(boolean left) {
		return Component.translatable(left ? "revive.evolving-threats.hint.lmb" : "revive.evolving-threats.hint.rmb");
	}

	private static void drawBar(GuiGraphicsExtractor graphics, Minecraft minecraft, int cx, int y,
			float fraction, int color, Component label) {
		int left = cx - BAR_WIDTH / 2;
		int filled = Math.round((BAR_WIDTH - 2) * Math.max(0.0f, Math.min(1.0f, fraction)));
		graphics.fill(left, y, left + BAR_WIDTH, y + BAR_HEIGHT, COLOR_BAR_BACK);
		graphics.fill(left + 1, y + 1, left + 1 + filled, y + BAR_HEIGHT - 1, color);
		graphics.centeredText(minecraft.font, label, cx, y + 1, COLOR_TEXT);
	}

	private static void drawButton(GuiGraphicsExtractor graphics, Minecraft minecraft, int cx, int y, boolean left) {
		boolean next = left == nextIsLeft;
		// Always a dark box. The button to press next gets a yellow frame and yellow letters.
		graphics.fill(cx - 14, y - 2, cx + 14, y + BAR_HEIGHT + 2, COLOR_BAR_BACK);
		if (next) {
			graphics.outline(cx - 14, y - 2, 28, BAR_HEIGHT + 4, COLOR_NEXT_BUTTON);
		}
		graphics.centeredText(minecraft.font, button(left), cx, y + 1, next ? COLOR_NEXT_BUTTON : COLOR_TEXT_DIM);
	}
}
