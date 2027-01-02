package com.example.mixin;

import com.example.infight.MobInfighting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.HurtBySensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Brain mobs (piglins, breezes) learn "I was hurt by X" from this sensor.
 * If both sides are hostile, forget that hit so they do not start a fight.
 */
@Mixin(HurtBySensor.class)
public class MobInfightingSensorMixin {

	@Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$ignoreHostileRevenge(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
		if (!MobInfighting.ignoreRevenge(entity, entity.getLastDamageSource())) {
			return;
		}
		entity.getBrain().eraseMemory(MemoryModuleType.HURT_BY);
		entity.getBrain().eraseMemory(MemoryModuleType.HURT_BY_ENTITY);
		ci.cancel();
	}
}
