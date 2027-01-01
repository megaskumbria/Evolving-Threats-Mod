package com.example.mixin;

import com.example.enderman.EndermanGlassStare;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The enderman's "who is staring at me?" search. It runs on the server.
 * When the usual search finds nobody, {@link EndermanGlassStare} looks again through glass.
 * The goal class is hidden inside Enderman, so it is named by a string.
 */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanLookForPlayerGoal")
public class EndermanGlassStareGoalMixin {

	@Redirect(
			method = "canUse",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerLevel;getNearestPlayer(Lnet/minecraft/world/entity/ai/targeting/TargetingConditions;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/player/Player;"
			)
	)
	private Player evolvingthreats$findThroughGlass(ServerLevel level, TargetingConditions conditions, LivingEntity source) {
		Player player = level.getNearestPlayer(conditions, source);
		if (player == null && source instanceof Enderman enderman) {
			return EndermanGlassStare.findStarerThroughGlass(level, enderman);
		}
		return player;
	}
}
