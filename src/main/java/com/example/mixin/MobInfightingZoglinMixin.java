package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zoglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A zoglin hit by a living thing immediately sets that thing as its attack target.
 * If both are hostile, skip that switch. Hunting nearby mobs is unchanged.
 */
@Mixin(Zoglin.class)
public class MobInfightingZoglinMixin {

	@Inject(method = "setAttackTarget", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$ignoreHostileRevenge(LivingEntity attacker, CallbackInfo ci) {
		if (MobInfighting.ignoreRevenge((Zoglin) (Object) this, attacker)) {
			ci.cancel();
		}
	}
}
