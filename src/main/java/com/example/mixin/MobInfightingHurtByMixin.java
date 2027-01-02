package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Goal-based revenge: after a hit the mob asks "who hurt me?" and attacks that mob.
 * If both are hostile, skip the goal so a zombie does not chase the skeleton that shot him.
 * The mob field lives on TargetGoal — read it through TargetGoalMobAccessor.
 */
@Mixin(HurtByTargetGoal.class)
public class MobInfightingHurtByMixin {

	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$ignoreHostileRevenge(CallbackInfoReturnable<Boolean> cir) {
		Mob mob = ((TargetGoalMobAccessor) (Object) this).evolvingthreats$getMob();
		LivingEntity attacker = mob.getLastHurtByMob();
		if (MobInfighting.ignoreRevenge(mob, attacker)) {
			cir.setReturnValue(false);
		}
	}
}
