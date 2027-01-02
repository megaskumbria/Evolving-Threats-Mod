package com.example.mixin;

import com.example.skeleton.CorrosionArrowSkeleton;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Milk clears potions. Corrosion is armor rust, so it is put back after the bucket.
 */
@Mixin(ClearAllStatusEffectsConsumeEffect.class)
public class CorrosionMilkMixin {

	@Inject(method = "apply", at = @At("RETURN"))
	private void evolvingthreats$keepCorrosion(
			Level level,
			ItemStack stack,
			LivingEntity entity,
			CallbackInfoReturnable<Boolean> cir) {
		if (level.isClientSide() || CorrosionArrowSkeleton.CORROSION == null) {
			return;
		}
		MobEffectInstance corrosion = entity.getEffect(CorrosionArrowSkeleton.CORROSION);
		if (corrosion != null) {
			return;
		}
		// The clear already ran. Restore from the copy saved at HEAD.
		if (evolvingthreats$saved != null) {
			entity.addEffect(evolvingthreats$saved);
			evolvingthreats$saved = null;
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private MobEffectInstance evolvingthreats$saved;

	@Inject(method = "apply", at = @At("HEAD"))
	private void evolvingthreats$saveCorrosion(
			Level level,
			ItemStack stack,
			LivingEntity entity,
			CallbackInfoReturnable<Boolean> cir) {
		evolvingthreats$saved = null;
		if (CorrosionArrowSkeleton.CORROSION == null) {
			return;
		}
		MobEffectInstance current = entity.getEffect(CorrosionArrowSkeleton.CORROSION);
		if (current != null) {
			evolvingthreats$saved = new MobEffectInstance(current);
		}
	}
}
