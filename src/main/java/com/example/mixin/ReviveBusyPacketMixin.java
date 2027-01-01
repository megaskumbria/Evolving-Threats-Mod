package com.example.mixin;

import com.example.revive.PlayerRevive;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server refuses hand and inventory actions from a player who is downed or raising someone,
 * even if their client does not block the keys.
 *
 * <p>Each hook sits right after ensureRunningOnSameThread: before that line the packet is still
 * on the network thread.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ReviveBusyPacketMixin {

	private static final String AFTER_THREAD_CHECK = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread"
			+ "(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

	@Shadow
	public ServerPlayer player;

	/** Drop, swap hands, spear stab. */
	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = AFTER_THREAD_CHECK, shift = At.Shift.AFTER), cancellable = true)
	private void evolvingthreats$busyAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
		if (!PlayerRevive.isBusy(player)) {
			return;
		}
		switch (packet.getAction()) {
			case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND, STAB -> {
				// The client already moved the item on its screen, so send the real inventory back.
				player.containerMenu.sendAllDataToRemote();
				ci.cancel();
			}
			default -> {
			}
		}
	}

	/** Hotbar slot change. */
	@Inject(method = "handleSetCarriedItem", at = @At(value = "INVOKE", target = AFTER_THREAD_CHECK, shift = At.Shift.AFTER), cancellable = true)
	private void evolvingthreats$busySlot(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
		if (PlayerRevive.isBusy(player)) {
			player.connection.send(new ClientboundSetHeldSlotPacket(player.getInventory().getSelectedSlot()));
			ci.cancel();
		}
	}

	/** Moving items inside any inventory screen. */
	@Inject(method = "handleContainerClick", at = @At(value = "INVOKE", target = AFTER_THREAD_CHECK, shift = At.Shift.AFTER), cancellable = true)
	private void evolvingthreats$busyInventory(ServerboundContainerClickPacket packet, CallbackInfo ci) {
		if (PlayerRevive.isBusy(player)) {
			player.containerMenu.sendAllDataToRemote();
			ci.cancel();
		}
	}

	@Inject(method = "handlePickItemFromBlock", at = @At(value = "INVOKE", target = AFTER_THREAD_CHECK, shift = At.Shift.AFTER), cancellable = true)
	private void evolvingthreats$busyPickBlock(ServerboundPickItemFromBlockPacket packet, CallbackInfo ci) {
		if (PlayerRevive.isBusy(player)) {
			ci.cancel();
		}
	}

	@Inject(method = "handlePickItemFromEntity", at = @At(value = "INVOKE", target = AFTER_THREAD_CHECK, shift = At.Shift.AFTER), cancellable = true)
	private void evolvingthreats$busyPickEntity(ServerboundPickItemFromEntityPacket packet, CallbackInfo ci) {
		if (PlayerRevive.isBusy(player)) {
			ci.cancel();
		}
	}
}
