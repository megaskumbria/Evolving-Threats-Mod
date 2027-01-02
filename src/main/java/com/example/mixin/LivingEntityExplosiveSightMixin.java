package com.example.mixin;

import com.example.skeleton.ExplosiveArrowSkeleton;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Explosive skeleton always sees the player through glass and ice.
 * After it already has the player, a solid wall does not stop the bow: it shoots the wall.
 * Runs at RETURN so the glass-sight roll cannot hide the player again.
 */
@Mixin(LivingEntity.class)
public class LivingEntityExplosiveSightMixin {

	@Inject(method = "hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"), cancellable = true)
	private void evolvingthreats$explosiveSight(Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(cir.getReturnValue())) {
			return;
		}
		if (!((Object) this instanceof AbstractSkeleton skeleton)) {
			return;
		}
		if (ExplosiveArrowSkeleton.keepOrSeePlayer(skeleton, target)) {
			cir.setReturnValue(true);
		}
	}
}
