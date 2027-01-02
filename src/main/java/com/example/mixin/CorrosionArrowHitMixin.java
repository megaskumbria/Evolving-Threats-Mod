package com.example.mixin;

import com.example.skeleton.CorrosionArrowSkeleton;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Arrow already hurt the player. Shield block does not call this.
 * Numbers and the effect live in {@link CorrosionArrowSkeleton}.
 */
@Mixin(AbstractArrow.class)
public class CorrosionArrowHitMixin {

	@Inject(method = "doPostHurtEffects", at = @At("HEAD"))
	private void evolvingthreats$corrosionHit(LivingEntity target, CallbackInfo ci) {
		if (target instanceof Player player) {
			CorrosionArrowSkeleton.onArrowHit((AbstractArrow) (Object) this, player);
		}
	}
}
