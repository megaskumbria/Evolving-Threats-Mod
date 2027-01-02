package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A piglin hit by another mob becomes angry and attacks. Skip that when the attacker is hostile.
 * Vanilla already ignores hits from other piglins.
 */
@Mixin(PiglinAi.class)
public class MobInfightingPiglinMixin {

	@Inject(method = "wasHurtBy", at = @At("HEAD"), cancellable = true)
	private static void evolvingthreats$ignoreHostileRevenge(
			ServerLevel level,
			Piglin piglin,
			LivingEntity attacker,
			CallbackInfo ci) {
		if (MobInfighting.ignoreRevenge(piglin, attacker)) {
			ci.cancel();
		}
	}
}
