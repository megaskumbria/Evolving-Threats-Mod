package com.example.mixin;

import com.example.skeleton.ExplosiveArrowSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After the arrow hits a block or a creature. Runs at RETURN so the vanilla stop happens first.
 * The blast itself lives in {@link ExplosiveArrowSkeleton}.
 */
@Mixin(AbstractArrow.class)
public class ExplosiveArrowHitMixin {

	@Inject(method = "onHitBlock", at = @At("RETURN"))
	private void evolvingthreats$explosiveBlock(BlockHitResult hit, CallbackInfo ci) {
		ExplosiveArrowSkeleton.onArrowHit((AbstractArrow) (Object) this);
	}

	@Inject(method = "onHitEntity", at = @At("RETURN"))
	private void evolvingthreats$explosiveEntity(EntityHitResult hit, CallbackInfo ci) {
		ExplosiveArrowSkeleton.onArrowHit((AbstractArrow) (Object) this, hit.getEntity());
	}
}
