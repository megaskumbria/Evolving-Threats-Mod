package com.example.mixin;

import com.example.ghast.FastGhast;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After the ghast creates a fireball. A fast ghast then gets a faster ball.
 * Speed lives in {@link FastGhast}.
 */
@Mixin(LargeFireball.class)
public class LargeFireballFastGhastMixin {

	@Inject(
			method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;I)V",
			at = @At("RETURN"))
	private void evolvingthreats$fastGhastShot(Level level, LivingEntity owner, Vec3 movement, int explosionPower, CallbackInfo ci) {
		FastGhast.boostFireball((LargeFireball) (Object) this);
	}
}
