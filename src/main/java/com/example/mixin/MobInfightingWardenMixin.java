package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A warden hit by anything living gains anger toward that attacker.
 * If the attacker is another hostile mob, clear that anger. Anger from footsteps and the player stays.
 */
@Mixin(Warden.class)
public class MobInfightingWardenMixin {

	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void evolvingthreats$ignoreHostileRevenge(
			ServerLevel level,
			DamageSource source,
			float damage,
			CallbackInfoReturnable<Boolean> cir) {
		if (!Boolean.TRUE.equals(cir.getReturnValue())) {
			return;
		}
		Warden warden = (Warden) (Object) this;
		if (!MobInfighting.ignoreRevenge(warden, source)) {
			return;
		}
		Entity attacker = source.getEntity();
		if (attacker == null) {
			return;
		}
		warden.clearAnger(attacker);
		if (warden.getTarget() == attacker) {
			warden.setTarget(null);
		}
		if (attacker instanceof LivingEntity living
				&& warden.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == living) {
			warden.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		}
	}
}
