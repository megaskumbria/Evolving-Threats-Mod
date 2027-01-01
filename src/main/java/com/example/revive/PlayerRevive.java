package com.example.revive;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;

/**
 * Downed / revive mode. Off unless the world creator turned it on, or a command did.
 * Not tied to the threat scale.
 *
 * <p>A lethal hit leaves the player lying in place. Another player clicks the body, switching
 * between right and left mouse buttons. While doing it the helper cannot move or act.
 * If nobody finishes in time, vanilla death happens (hardcore: no respawn).
 */
public final class PlayerRevive {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * Default seconds a downed player can still be raised. The world creator can pick another number.
	 * Larger — more time to run back. Smaller — harder to save a friend.
	 */
	public static final int DEFAULT_SECONDS = 35;

	/** Shortest time the create-world box and the command accept. */
	public static final int MIN_SECONDS = 5;

	/** Longest time the create-world box and the command accept. */
	public static final int MAX_SECONDS = 300;

	/**
	 * How many correct clicks (right, left, right, left...) finish a revive.
	 * Larger — longer to raise. Smaller — almost instant.
	 */
	public static final int CLICKS_NEEDED = 16;

	/**
	 * Which button starts the sequence. false = right button first, true = left button first.
	 * After that the buttons must take turns.
	 */
	public static final boolean FIRST_BUTTON_IS_LEFT = false;

	/**
	 * What the same button twice in a row does. false = that click is just ignored.
	 * true = it also drops progress to 0 (harsher). Either way it does not give the helper more time.
	 */
	public static final boolean WRONG_BUTTON_RESETS_PROGRESS = false;

	/**
	 * If the next correct click is later than this, the attempt ends and the helper can move again.
	 * 12 ticks = 0.6 seconds.
	 * Larger — slow clicking still works. Smaller — you must click faster.
	 */
	public static final int MAX_CLICK_GAP_TICKS = 12;

	/**
	 * How close (blocks) the helper must stay to the body.
	 * Larger — can click from farther. Smaller — must stand on the body.
	 */
	public static final double REVIVE_RANGE = 3.0;

	/**
	 * How far (blocks) a downed player or a helper may drift before the server pulls them back.
	 * Larger — softer, small pushes show. Smaller — rigid, but may jitter on a slow connection.
	 */
	public static final double ANCHOR_TOLERANCE = 0.1;

	/**
	 * Client side only: "is the entity with this id a lying body?". ReviveClient fills it in,
	 * so that PlayerRevivePoseMixin can keep the local player lying down on a remote server too.
	 */
	public static IntPredicate clientBodies = id -> false;

	/**
	 * Health after a successful revive, as a fraction of max health. 0.5 = half (10 HP on a normal player).
	 * Larger — safer after standing up. Smaller — easier to drop again.
	 */
	public static final float REVIVE_HEALTH_FRACTION = 0.5f;

	// ========================================================================

	/**
	 * Called once at mod start (from ReviveEvents.register). Loading this class registers the
	 * game rules, and that must happen before the game registries are frozen.
	 */
	public static void init() {
	}

	public static final GameRule<Boolean> ENABLED = GameRuleBuilder.forBoolean(false)
			.category(GameRuleCategory.PLAYER)
			.buildAndRegister(com.example.EvolvingThreats.id("revive"));

	public static final GameRule<Integer> SECONDS = GameRuleBuilder.forInteger(DEFAULT_SECONDS)
			.category(GameRuleCategory.PLAYER)
			.range(MIN_SECONDS, MAX_SECONDS)
			.buildAndRegister(com.example.EvolvingThreats.id("revive_seconds"));

	private static final Map<UUID, Downed> DOWNED = new HashMap<>();
	private static final Map<UUID, Attempt> ATTEMPTS = new HashMap<>();

	private PlayerRevive() {
	}

	public static int clampSeconds(int seconds) {
		return Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
	}

	public static boolean enabled(MinecraftServer server) {
		return Boolean.TRUE.equals(server.getGameRules().get(ENABLED));
	}

	public static int seconds(MinecraftServer server) {
		Integer value = server.getGameRules().get(SECONDS);
		return clampSeconds(value == null ? DEFAULT_SECONDS : value);
	}

	public static void applyWorldSetup(MinecraftServer server) {
		if (ReviveWorldSetup.pendingEnabled == null) {
			return;
		}
		server.getGameRules().set(ENABLED, ReviveWorldSetup.pendingEnabled, server);
		server.getGameRules().set(SECONDS, clampSeconds(ReviveWorldSetup.pendingSeconds), server);
		ReviveWorldSetup.clear();
	}

	public static boolean isDowned(Player player) {
		if (player == null) {
			return false;
		}
		Downed state = DOWNED.get(player.getUUID());
		return state != null && !state.finishing;
	}

	public static boolean isFinishing(ServerPlayer player) {
		Downed state = DOWNED.get(player.getUUID());
		return state != null && state.finishing;
	}

	/**
	 * Called from ServerPlayer.die. true — death was turned into the downed state.
	 */
	public static boolean tryDown(ServerPlayer player, DamageSource source) {
		if (isFinishing(player) || isDowned(player)) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!enabled(level.getServer())) {
			return false;
		}
		if (player.isCreative() || player.isSpectator() || player.gameMode() == GameType.SPECTATOR) {
			return false;
		}
		if (isUnsavable(player, source)) {
			return false;
		}

		int ticks = seconds(level.getServer()) * 20;
		Downed state = new Downed(source, ticks, null);
		DOWNED.put(player.getUUID(), state);
		applyDownedBody(player, ticks);
		broadcastBody(player, true);
		sync(player.getUUID());
		ReviveMobs.forget(player);
		return true;
	}

	public static boolean isUnsavable(ServerPlayer player, DamageSource source) {
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)) {
			return true;
		}
		return player.getY() < player.level().getMinY();
	}

	/** Is this entity a body that can be raised (a downed player or the test armor stand)? */
	public static boolean isBody(Entity entity) {
		Downed state = DOWNED.get(entity.getUUID());
		return state != null && !state.finishing;
	}

	/** Is this player in the middle of raising someone? */
	public static boolean isReviving(Player player) {
		return findAttemptByHelper(player.getUUID()) != null;
	}

	/** Downed or raising: the server refuses items, attacks, inventory and slot changes. */
	public static boolean isBusy(Player player) {
		return isDowned(player) || isReviving(player);
	}

	/** TEST ONLY: lets an armor stand be raised with the same rules as a player. */
	static void addTestBody(ArmorStand stand, int ticks) {
		DOWNED.put(stand.getUUID(), new Downed(null, ticks, stand));
		for (ServerPlayer viewer : stand.level().getServer().getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(viewer, new BodyPayload(stand.getId(), true));
		}
	}

	/** Runs once per server tick: attempts, timers and deaths for every body. */
	public static void tick(MinecraftServer server) {
		rememberServer(server);
		// A copy, because a body can be removed from the map inside the loop.
		for (UUID id : List.copyOf(DOWNED.keySet())) {
			Downed state = DOWNED.get(id);
			if (state == null || state.finishing) {
				continue;
			}
			LivingEntity body = body(id, state);
			if (body == null || (state.testStand != null && body.isRemoved())) {
				stopAttempt(id);
				if (state.testStand != null) {
					DOWNED.remove(id);
				}
				continue;
			}
			if (body instanceof ServerPlayer player) {
				if (player.getY() < player.level().getMinY()) {
					finishDeath(player);
					continue;
				}
				holdBody(player);
				state.anchor = holdAt(player, state.anchor);
				if (player.tickCount % ReviveMobs.FORGET_EVERY_TICKS == 0) {
					ReviveMobs.forget(player);
				}
			}
			tickAttempt(id, body);
			// The timer stands still while someone is raising.
			if (!ATTEMPTS.containsKey(id)) {
				state.remainingTicks--;
				if (state.remainingTicks <= 0) {
					if (body instanceof ServerPlayer player) {
						finishDeath(player);
					} else {
						removeTestBody(state, "Test body: time is up.");
					}
					continue;
				}
			}
			if (body.tickCount % 5 == 0) {
				sync(id);
			}
		}
	}

	private static void tickAttempt(UUID bodyId, LivingEntity body) {
		Attempt attempt = ATTEMPTS.get(bodyId);
		if (attempt == null) {
			return;
		}
		ServerPlayer helper = findPlayer(attempt.helperId);
		if (helper == null || !canRaise(helper, body)
				|| body.level().getGameTime() - attempt.lastClickGameTime > MAX_CLICK_GAP_TICKS) {
			stopAttempt(bodyId);
			return;
		}
		attempt.anchor = holdAt(helper, attempt.anchor);
	}

	private static boolean canRaise(ServerPlayer helper, LivingEntity body) {
		return helper != body && helper.isAlive() && !helper.isRemoved() && !helper.isSpectator()
				&& !helper.isPassenger() && !isDowned(helper)
				&& helper.level() == body.level()
				&& helper.distanceTo(body) <= REVIVE_RANGE;
	}

	/**
	 * Keeps a downed player or a helper on one spot. Looking around stays free.
	 * Returns the spot to use next tick: falling is allowed (no hanging in the air), going up is not.
	 */
	private static Vec3 holdAt(ServerPlayer player, Vec3 anchor) {
		if (player.getY() < anchor.y) {
			anchor = new Vec3(anchor.x, player.getY(), anchor.z);
		}
		player.setDeltaMovement(Vec3.ZERO);
		if (player.position().distanceTo(anchor) > ANCHOR_TOLERANCE) {
			// Rotation is "relative 0", so the camera is not turned.
			player.connection.teleport(new PositionMoveRotation(anchor, Vec3.ZERO, 0.0f, 0.0f),
					EnumSet.of(Relative.X_ROT, Relative.Y_ROT));
		}
		return anchor;
	}

	/** One mouse click on a body. left = left mouse button. Called by both click events. */
	public static void onClick(ServerPlayer helper, Entity target, boolean left) {
		Downed state = DOWNED.get(target.getUUID());
		if (state == null || state.finishing || !(target instanceof LivingEntity body) || !canRaise(helper, body)) {
			return;
		}
		UUID bodyId = body.getUUID();
		Attempt attempt = ATTEMPTS.get(bodyId);
		long now = body.level().getGameTime();
		if (attempt == null) {
			if (left != FIRST_BUTTON_IS_LEFT || findAttemptByHelper(helper.getUUID()) != null) {
				return;
			}
			attempt = new Attempt(helper.getUUID(), helper.position());
			ATTEMPTS.put(bodyId, attempt);
			helper.stopUsingItem();
			helper.closeContainer();
		} else if (!attempt.helperId.equals(helper.getUUID())) {
			return;
		} else if (left != attempt.nextIsLeft) {
			if (WRONG_BUTTON_RESETS_PROGRESS) {
				attempt.clicks = 0;
				attempt.nextIsLeft = FIRST_BUTTON_IS_LEFT;
				sync(bodyId);
			}
			return;
		}
		attempt.lastClickGameTime = now;
		attempt.nextIsLeft = !left;
		attempt.clicks++;
		if (attempt.clicks >= CLICKS_NEEDED) {
			if (body instanceof ServerPlayer player) {
				succeed(player);
			} else {
				removeTestBody(state, "Test body revived.");
			}
			return;
		}
		sync(bodyId);
	}

	public static void onHelperHurt(ServerPlayer helper) {
		UUID bodyId = findAttemptByHelper(helper.getUUID());
		if (bodyId != null) {
			stopAttempt(bodyId);
		}
	}

	public static void onLeave(ServerPlayer player) {
		if (isDowned(player)) {
			stopAttempt(player.getUUID());
			syncClear(player);
		}
		onHelperHurt(player);
	}

	public static void rememberSavedDowned(ServerPlayer player, boolean downed, int remainingTicks) {
		if (downed && remainingTicks > 0) {
			PENDING_RESTORE.put(player.getUUID(), remainingTicks);
		}
	}

	public static void restoreIfSaved(ServerPlayer player) {
		Integer ticks = PENDING_RESTORE.remove(player.getUUID());
		if (ticks == null || ticks <= 0) {
			return;
		}
		Downed state = new Downed(player.damageSources().generic(), ticks, null);
		state.totalTicks = Math.max(ticks, seconds(player.level().getServer()) * 20);
		DOWNED.put(player.getUUID(), state);
		applyDownedBody(player, ticks);
	}

	public static void writeSave(ServerPlayer player, net.minecraft.world.level.storage.ValueOutput output) {
		Downed state = DOWNED.get(player.getUUID());
		if (state == null || state.finishing) {
			return;
		}
		output.putBoolean("EvolvingThreatsDowned", true);
		output.putInt("EvolvingThreatsDownedTicks", state.remainingTicks);
	}

	public static void clearRuntime() {
		DOWNED.clear();
		ATTEMPTS.clear();
		PENDING_RESTORE.clear();
		SERVER = null;
	}

	public static void setEnabled(MinecraftServer server, boolean enabled) {
		server.getGameRules().set(ENABLED, enabled, server);
	}

	public static void setSeconds(MinecraftServer server, int seconds) {
		server.getGameRules().set(SECONDS, clampSeconds(seconds), server);
	}

	private static void succeed(ServerPlayer player) {
		// Stop first: it also tells the helper that they can move again.
		stopAttempt(player.getUUID());
		Downed state = DOWNED.remove(player.getUUID());
		if (state == null) {
			return;
		}
		clearDownedBody(player);
		broadcastBody(player, false);
		float health = Math.max(1.0f, player.getMaxHealth() * REVIVE_HEALTH_FRACTION);
		player.setHealth(health);
		player.deathTime = 0;
		syncClear(player);
		player.sendSystemMessage(Component.translatable("revive.evolving-threats.raised"));
	}

	private static void finishDeath(ServerPlayer player) {
		Downed state = DOWNED.get(player.getUUID());
		if (state == null || state.finishing) {
			return;
		}
		stopAttempt(player.getUUID());
		state.finishing = true;
		clearDownedBody(player);
		broadcastBody(player, false);
		syncClear(player);
		player.setHealth(0.0f);
		player.die(state.source);
		DOWNED.remove(player.getUUID());
	}

	private static void applyDownedBody(ServerPlayer player, int ticks) {
		player.setHealth(1.0f);
		player.deathTime = 0;
		player.setDeltaMovement(Vec3.ZERO);
		player.closeContainer();
		player.stopUsingItem();
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		player.getAbilities().invulnerable = true;
		player.onUpdateAbilities();
		// PlayerRevivePoseMixin keeps this pose: without it the game stands the player up every tick.
		player.setPose(Pose.SWIMMING);
		Downed state = DOWNED.get(player.getUUID());
		if (state != null) {
			state.anchor = player.position();
		}
		holdBody(player);
		player.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks + 40, 0, false, false, true));
		player.setGlowingTag(true);
	}

	private static void holdBody(ServerPlayer player) {
		player.setDeltaMovement(Vec3.ZERO);
		player.setGlowingTag(true);
		player.getAbilities().invulnerable = true;
		// Set every tick, not only when low: otherwise natural regeneration raises health above 1 while downed.
		player.setHealth(1.0f);
		player.hurtTime = 0;
	}

	private static void clearDownedBody(ServerPlayer player) {
		player.getAbilities().invulnerable = player.isCreative();
		player.onUpdateAbilities();
		player.setPose(Pose.STANDING);
		player.setGlowingTag(false);
		player.removeEffect(MobEffects.GLOWING);
	}

	private static void removeTestBody(Downed state, String message) {
		UUID id = state.testStand.getUUID();
		stopAttempt(id);
		DOWNED.remove(id);
		for (ServerPlayer player : SERVER.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, new BodyPayload(state.testStand.getId(), false));
			player.sendSystemMessage(Component.literal(message));
		}
		state.testStand.remove(Entity.RemovalReason.DISCARDED);
	}

	private static void stopAttempt(UUID bodyId) {
		Attempt attempt = ATTEMPTS.remove(bodyId);
		if (attempt == null) {
			return;
		}
		sync(bodyId);
		ServerPlayer helper = findPlayer(attempt.helperId);
		if (helper != null) {
			ServerPlayNetworking.send(helper, RevivePayload.cleared());
		}
	}

	/** The id of the body this player is raising, or null. */
	private static UUID findAttemptByHelper(UUID helperId) {
		for (Map.Entry<UUID, Attempt> entry : ATTEMPTS.entrySet()) {
			if (entry.getValue().helperId.equals(helperId)) {
				return entry.getKey();
			}
		}
		return null;
	}

	private static LivingEntity body(UUID id, Downed state) {
		return state.testStand != null ? state.testStand : findPlayer(id);
	}

	private static ServerPlayer findPlayer(UUID id) {
		return SERVER == null ? null : SERVER.getPlayerList().getPlayer(id);
	}

	private static MinecraftServer SERVER;
	private static final Map<UUID, Integer> PENDING_RESTORE = new HashMap<>();

	public static void rememberServer(MinecraftServer server) {
		SERVER = server;
	}

	/** Sends the timer to the downed player and the progress bar data to the helper. */
	private static void sync(UUID bodyId) {
		Downed state = DOWNED.get(bodyId);
		if (state == null) {
			return;
		}
		Attempt attempt = ATTEMPTS.get(bodyId);
		int remaining = Math.max(0, state.remainingTicks);
		int clicks = attempt == null ? 0 : attempt.clicks;
		boolean nextIsLeft = attempt == null ? FIRST_BUTTON_IS_LEFT : attempt.nextIsLeft;
		ServerPlayer downed = state.testStand == null ? findPlayer(bodyId) : null;
		if (downed != null) {
			ServerPlayNetworking.send(downed, new RevivePayload(
					true, remaining, state.totalTicks, attempt != null, clicks, CLICKS_NEEDED, false, nextIsLeft));
		}
		ServerPlayer helper = attempt == null ? null : findPlayer(attempt.helperId);
		if (helper != null) {
			ServerPlayNetworking.send(helper, new RevivePayload(
					false, remaining, state.totalTicks, true, clicks, CLICKS_NEEDED, true, nextIsLeft));
		}
	}

	private static void syncClear(ServerPlayer player) {
		ServerPlayNetworking.send(player, RevivePayload.cleared());
	}

	public static void syncJoin(ServerPlayer player) {
		restoreIfSaved(player);
		if (isDowned(player)) {
			applyDownedBody(player, DOWNED.get(player.getUUID()).remainingTicks);
			broadcastBody(player, true);
			sync(player.getUUID());
		} else {
			syncClear(player);
		}
		// A player who joins later must also see bodies that are already lying on the ground.
		MinecraftServer server = player.level().getServer();
		for (Map.Entry<UUID, Downed> entry : DOWNED.entrySet()) {
			LivingEntity body = entry.getValue().testStand != null
					? entry.getValue().testStand
					: server.getPlayerList().getPlayer(entry.getKey());
			if (body != null && body != player) {
				ServerPlayNetworking.send(player, new BodyPayload(body.getId(), true));
			}
		}
	}

	/** Tell every online player whether this body is lying down (revive / death / downed). */
	private static void broadcastBody(ServerPlayer body, boolean downed) {
		MinecraftServer server = body.level().getServer();
		for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(viewer, new BodyPayload(body.getId(), downed));
		}
	}

	private static final class Downed {
		final DamageSource source;
		/** Only for the test body, null for a real player. */
		final ArmorStand testStand;
		int remainingTicks;
		int totalTicks;
		boolean finishing;
		/** Where the downed player lies. */
		Vec3 anchor;

		Downed(DamageSource source, int remainingTicks, ArmorStand testStand) {
			this.source = source;
			this.remainingTicks = remainingTicks;
			this.totalTicks = remainingTicks;
			this.testStand = testStand;
		}
	}

	private static final class Attempt {
		final UUID helperId;
		/** Where the helper stands while raising. */
		Vec3 anchor;
		int clicks;
		boolean nextIsLeft = FIRST_BUTTON_IS_LEFT;
		long lastClickGameTime;

		Attempt(UUID helperId, Vec3 anchor) {
			this.helperId = helperId;
			this.anchor = anchor;
		}
	}
}
