package com.example.mixin;

import com.example.entity.ExplosiveSkeletonEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/* Saves the explosive-arrow mark so a reloaded skeleton keeps exploding arrows. */
@Mixin(Mob.class)
public class ExplosiveSkeletonSaveMixin {

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$saveExplosive(ValueOutput output, CallbackInfo ci) {
		if ((Object) this instanceof ExplosiveSkeletonEntity data && data.evolvingthreats$isExplosive()) {
			output.putBoolean("EvolvingThreatsExplosive", true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$loadExplosive(ValueInput input, CallbackInfo ci) {
		if ((Object) this instanceof ExplosiveSkeletonEntity data) {
			data.evolvingthreats$setExplosive(input.getBooleanOr("EvolvingThreatsExplosive", false));
		}
	}
}
