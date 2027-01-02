package com.example.mixin;

import com.example.skeleton.CorrosionArrowSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/* After the arrow moves, a corrosion shot leaves a green trail. */
@Mixin(AbstractArrow.class)
public class CorrosionArrowTickMixin {

	@Inject(method = "tick", at = @At("RETURN"))
	private void evolvingthreats$corrosionTrail(CallbackInfo ci) {
		CorrosionArrowSkeleton.trail((AbstractArrow) (Object) this);
	}
}
