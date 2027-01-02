package com.example.mixin;

import com.example.entity.FastGhastEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ghast remembers it is a fast shooter after the world loads. */
@Mixin(Ghast.class)
public class GhastFastMixin implements FastGhastEntity {

	@Unique
	private boolean evolvingthreats$fastGhast;

	@Override
	public boolean evolvingthreats$isFastGhast() {
		return evolvingthreats$fastGhast;
	}

	@Override
	public void evolvingthreats$setFastGhast(boolean fast) {
		this.evolvingthreats$fastGhast = fast;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$saveFastGhast(ValueOutput output, CallbackInfo ci) {
		if (evolvingthreats$fastGhast) {
			output.putBoolean("EvolvingThreatsFastGhast", true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$loadFastGhast(ValueInput input, CallbackInfo ci) {
		evolvingthreats$fastGhast = input.getBooleanOr("EvolvingThreatsFastGhast", false);
	}
}
