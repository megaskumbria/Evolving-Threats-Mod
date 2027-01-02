package com.example.mixin;

import com.example.entity.CorrosionSkeletonEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/* Saves Corrosion I–III so a reloaded skeleton keeps the same arrows. */
@Mixin(Mob.class)
public class CorrosionSkeletonSaveMixin {

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$saveCorrosion(ValueOutput output, CallbackInfo ci) {
		if ((Object) this instanceof CorrosionSkeletonEntity data && data.evolvingthreats$getCorrosionLevel() > 0) {
			output.putInt("EvolvingThreatsCorrosion", data.evolvingthreats$getCorrosionLevel());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$loadCorrosion(ValueInput input, CallbackInfo ci) {
		if ((Object) this instanceof CorrosionSkeletonEntity data) {
			data.evolvingthreats$setCorrosionLevel(input.getIntOr("EvolvingThreatsCorrosion", 0));
		}
	}
}
