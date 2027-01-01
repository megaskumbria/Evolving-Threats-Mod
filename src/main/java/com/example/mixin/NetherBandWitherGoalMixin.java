package com.example.mixin;

import com.example.entity.ai.NetherBandWitherMarchGoal;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the walk-to-the-point goal to every wither skeleton.
 * WitherSkeleton declares its own registerGoals, so the hook goes on that class directly.
 * The goal does nothing unless the skeleton is a member of the skeleton band (see NetherBandMember).
 */
@Mixin(WitherSkeleton.class)
public class NetherBandWitherGoalMixin {

	@Inject(method = "registerGoals", at = @At("RETURN"))
	private void evolvingthreats$bandMarch(CallbackInfo ci) {
		WitherSkeleton self = (WitherSkeleton) (Object) this;
		// Priority 5 is below melee, so a fight in progress is not interrupted. Same slot as the illager march.
		self.getGoalSelector().addGoal(5, new NetherBandWitherMarchGoal(self));
	}
}
