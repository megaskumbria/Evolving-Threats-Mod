package com.example.mixin;

import com.example.revive.PlayerRevive;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * No mob can take a downed player as its target, whichever goal or mod mechanic asks:
 * the request turns into "no target".
 */
@Mixin(Mob.class)
public class MobReviveTargetMixin {

	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity evolvingthreats$ignoreDowned(LivingEntity target) {
		return target instanceof Player player && PlayerRevive.isDowned(player) ? null : target;
	}
}
