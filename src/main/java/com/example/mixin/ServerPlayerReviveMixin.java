package com.example.mixin;

import com.example.revive.PlayerRevive;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Turns a lethal hit into the downed state, and keeps the body from dropping items.
 * Totems still run before die(), so a totem save never reaches this.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerReviveMixin {

	@Inject(method = "die", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$downInsteadOfDeath(DamageSource source, CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (PlayerRevive.isFinishing(player)) {
			return;
		}
		if (PlayerRevive.tryDown(player, source)) {
			ci.cancel();
		}
	}

	@Inject(method = "drop(Z)V", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$noDropWhileDowned(boolean all, CallbackInfo ci) {
		if (PlayerRevive.isDowned((ServerPlayer) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
			at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$noDropStackWhileDowned(
			ItemStack stack,
			boolean throwRandomly,
			net.minecraft.util.Prediction prediction,
			CallbackInfoReturnable<ItemEntity> cir) {
		if (PlayerRevive.isDowned((ServerPlayer) (Object) this)) {
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$saveDowned(ValueOutput output, CallbackInfo ci) {
		PlayerRevive.writeSave((ServerPlayer) (Object) this, output);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$loadDowned(ValueInput input, CallbackInfo ci) {
		boolean downed = input.getBooleanOr("EvolvingThreatsDowned", false);
		int ticks = input.getIntOr("EvolvingThreatsDownedTicks", 0);
		if (downed) {
			PlayerRevive.rememberSavedDowned((ServerPlayer) (Object) this, true, ticks);
		}
	}
}
