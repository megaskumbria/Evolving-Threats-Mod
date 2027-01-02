package com.example.mixin;

import com.example.skeleton.ExplosiveArrowSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/* After the arrow moves, an explosive shot leaves a gray-white trail. */
@Mixin(AbstractArrow.class)
public class ExplosiveArrowTickMixin {

	@Inject(method = "tick", at = @At("RETURN"))
	private void evolvingthreats$explosiveTrail(CallbackInfo ci) {
		ExplosiveArrowSkeleton.trail((AbstractArrow) (Object) this);
	}
}
