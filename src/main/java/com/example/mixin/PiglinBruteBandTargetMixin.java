package com.example.mixin;

import com.example.piglin.NetherBand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hell berserk in the band does not take a band hoglin or a band piglin as his target.
 * He still attacks the player, gold armor or not — that was already true for a brute.
 */
@Mixin(PiglinBruteAi.class)
public class PiglinBruteBandTargetMixin {

	@Inject(method = "isNearestValidAttackTarget", at = @At("RETURN"), cancellable = true)
	private static void evolvingthreats$berserkIgnoresBand(
			ServerLevel level,
			AbstractPiglin brute,
			LivingEntity target,
			CallbackInfoReturnable<Boolean> cir) {
		if (NetherBand.isMember(brute) && NetherBand.isMember(target)) {
			cir.setReturnValue(false);
		}
	}
}
