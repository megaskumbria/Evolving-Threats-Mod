package com.example.mixin;

import com.example.piglin.NetherBand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Band piglins do not hunt the band's hoglins, do not ride them, and do attack a player in gold.
 * Other piglins are unchanged.
 */
@Mixin(Piglin.class)
public class PiglinBandMixin {

	@Inject(method = "canHunt", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$bandDoesNotHunt(CallbackInfoReturnable<Boolean> cir) {
		if (NetherBand.isMember((Mob) (Object) this)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$bandDoesNotRide(Entity vehicle, boolean force, boolean send, CallbackInfoReturnable<Boolean> cir) {
		if (NetherBand.isMember((Mob) (Object) this) && NetherBand.isMember(vehicle)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "customServerAiStep", at = @At("RETURN"))
	private void evolvingthreats$bandAttacksGold(ServerLevel level, CallbackInfo ci) {
		NetherBand.noticeGoldPlayer((Piglin) (Object) this);
	}
}
