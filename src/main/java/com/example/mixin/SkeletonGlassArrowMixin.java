package com.example.mixin;

import com.example.skeleton.SkeletonGlassArrow;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After an arrow hits a block. Runs at RETURN so the vanilla stop happens first.
 * The rules are in {@link SkeletonGlassArrow}.
 */
@Mixin(AbstractArrow.class)
public class SkeletonGlassArrowMixin {

	@Inject(method = "onHitBlock", at = @At("RETURN"))
	private void evolvingthreats$glassHit(BlockHitResult hit, CallbackInfo ci) {
		SkeletonGlassArrow.onBlockHit((AbstractArrow) (Object) this, hit);
	}
}
