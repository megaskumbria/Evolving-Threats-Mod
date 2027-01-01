package com.example.revive;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Hooks revive into death, damage, mouse clicks, and world start.
 * These are the server rules. The client side of the same clicks is in client/revive/ReviveClient.
 */
public final class ReviveEvents {

	private ReviveEvents() {
	}

	public static void register() {
		// Load PlayerRevive now, so its game rules register during mod start (see PlayerRevive.init).
		PlayerRevive.init();
		PayloadTypeRegistry.clientboundPlay().register(RevivePayload.TYPE, RevivePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BodyPayload.TYPE, BodyPayload.CODEC);

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			PlayerRevive.rememberServer(server);
			PlayerRevive.applyWorldSetup(server);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PlayerRevive.clearRuntime());

		ServerTickEvents.END_SERVER_TICK.register(PlayerRevive::tick);

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof Player player && PlayerRevive.isDowned(player)) {
				return false;
			}
			return true;
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			if (entity instanceof ServerPlayer player && damageTaken > 0.0f) {
				PlayerRevive.onHelperHurt(player);
			}
		});

		// Right click on an entity. The client side returns PASS here and is handled by ReviveClient.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer helper)) {
				return InteractionResult.PASS;
			}
			if (PlayerRevive.isBody(entity)) {
				PlayerRevive.onClick(helper, entity, false);
				return InteractionResult.SUCCESS;
			}
			return PlayerRevive.isBusy(helper) ? InteractionResult.FAIL : InteractionResult.PASS;
		});

		// Left click on an entity. Any result except PASS means no damage. Other mobs are hit as usual.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer helper)) {
				return InteractionResult.PASS;
			}
			if (PlayerRevive.isBody(entity)) {
				PlayerRevive.onClick(helper, entity, true);
				return InteractionResult.SUCCESS;
			}
			return PlayerRevive.isBusy(helper) ? InteractionResult.FAIL : InteractionResult.PASS;
		});

		UseItemCallback.EVENT.register((player, level, hand) ->
				!level.isClientSide() && PlayerRevive.isBusy(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				!level.isClientSide() && PlayerRevive.isBusy(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				!level.isClientSide() && PlayerRevive.isBusy(player) ? InteractionResult.FAIL : InteractionResult.PASS);

		ServerPlayerEvents.LEAVE.register(PlayerRevive::onLeave);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> PlayerRevive.syncJoin(handler.getPlayer()));
	}
}
