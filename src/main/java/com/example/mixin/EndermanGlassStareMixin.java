package com.example.mixin;

import com.example.enderman.EndermanGlassStare;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The moment an enderman asks whether the player is staring at him.
 * Pumpkin is checked just before this call. The glass rule is in {@link EndermanGlassStare}.
 */
@Mixin(Enderman.class)
public class EndermanGlassStareMixin {

	@Redirect(
			method = "isBeingStaredBy",
			at = @At(
					value = "INVOKE",
					// The owner must be Enderman, not LivingEntity: javac records the call with the
					// subclass as owner, so a LivingEntity owner matches nothing and the mixin fails at startup.
					target = "Lnet/minecraft/world/entity/monster/Enderman;isLookingAtMe(Lnet/minecraft/world/entity/LivingEntity;DZZ[D)Z"
			)
	)
	// For a redirect on an instance call, Mixin requires the receiver (the Enderman) as the first parameter.
	private boolean evolvingthreats$glassStare(
			Enderman enderman,
			LivingEntity target,
			double cone,
			boolean adjustForDistance,
			boolean seeThroughTransparentBlocks,
			double[] gazeHeights) {
		return EndermanGlassStare.stared(
				enderman,
				target,
				cone,
				adjustForDistance,
				seeThroughTransparentBlocks,
				gazeHeights);
	}
}
