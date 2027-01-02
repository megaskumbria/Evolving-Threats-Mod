package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Same as piglins: a brute hit by a hostile mob does not turn and fight that mob.
 */
@Mixin(PiglinBruteAi.class)
public class MobInfightingPiglinBruteMixin {

	@Inject(method = "wasHurtBy", at = @At("HEAD"), cancellable = true)
	private static void evolvingthreats$ignoreHostileRevenge(
			ServerLevel level,
			PiglinBrute brute,
			LivingEntity attacker,
			CallbackInfo ci) {
		if (MobInfighting.ignoreRevenge(brute, attacker)) {
			ci.cancel();
		}
	}
}
