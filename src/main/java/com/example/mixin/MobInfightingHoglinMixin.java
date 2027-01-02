package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.hoglin.HoglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An adult hoglin hit by another mob retaliates. Skip that when the attacker is hostile.
 * Piglins still hunt hoglins the usual way: that is hunting, not revenge for a stray hit.
 */
@Mixin(HoglinAi.class)
public class MobInfightingHoglinMixin {

	@Inject(method = "wasHurtBy", at = @At("HEAD"), cancellable = true)
	private static void evolvingthreats$ignoreHostileRevenge(
			ServerLevel level,
			Hoglin hoglin,
			LivingEntity attacker,
			CallbackInfo ci) {
		if (MobInfighting.ignoreRevenge(hoglin, attacker)) {
			ci.cancel();
		}
	}
}
