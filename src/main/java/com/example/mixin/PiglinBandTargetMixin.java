package com.example.mixin;

import com.example.piglin.NetherBand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The piglin brain drops a target it does not consider valid.
 * Band mates are never valid. A player in gold armor stays valid for a band piglin.
 */
@Mixin(PiglinAi.class)
public class PiglinBandTargetMixin {

	@Inject(method = "isNearestValidAttackTarget", at = @At("RETURN"), cancellable = true)
	private static void evolvingthreats$bandTarget(
			ServerLevel level,
			Piglin piglin,
			LivingEntity target,
			CallbackInfoReturnable<Boolean> cir) {
		if (!NetherBand.isMember(piglin)) {
			return;
		}
		if (NetherBand.isMember(target)) {
			cir.setReturnValue(false);
			return;
		}
		if (!cir.getReturnValue()
				&& target instanceof Player
				&& piglin.canAttack(target)
				&& PiglinAi.isWearingSafeArmor(target)) {
			cir.setReturnValue(true);
		}
	}
}
