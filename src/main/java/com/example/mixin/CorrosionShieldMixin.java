package com.example.mixin;

import com.example.skeleton.CorrosionArrowSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Shield already blocked. A corrosion arrow then eats a quarter of the shield.
 * The player does not get Corrosion from a blocked shot.
 */
@Mixin(LivingEntity.class)
public class CorrosionShieldMixin {

	@Inject(method = "applyItemBlocking", at = @At("RETURN"))
	private void evolvingthreats$corrosionShield(
			ServerLevel level,
			DamageSource source,
			float damage,
			CallbackInfoReturnable<Optional<Float>> cir) {
		Optional<Float> blocked = cir.getReturnValue();
		if (blocked.isEmpty() || blocked.get() <= 0.0F) {
			return;
		}
		if ((Object) this instanceof Player player) {
			CorrosionArrowSkeleton.onShieldBlock(player, source);
		}
	}
}
