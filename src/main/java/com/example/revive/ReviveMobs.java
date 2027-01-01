package com.example.revive;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/**
 * Mobs lose interest in a downed player. Three layers:
 * 1) PlayerReviveActionMixin: a downed player is not seen as an enemy;
 * 2) MobReviveTargetMixin: nothing can set a downed player as a target;
 * 3) this class: mobs that were already after the player forget them.
 */
public final class ReviveMobs {

	// ===================== SETTINGS =====================

	/** How far (blocks) from the body mobs are told to forget. Bigger = reaches farther chasers. */
	private static final double FORGET_RADIUS = 128.0;

	/** How often (ticks) it is repeated while the player lies. 20 ticks = 1 second. */
	public static final int FORGET_EVERY_TICKS = 10;

	// ====================================================

	private ReviveMobs() {
	}

	public static void forget(ServerPlayer player) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FORGET_RADIUS))) {
			Brain<?> brain = mob.getBrain();
			boolean chasing = mob.getTargetUnchecked() == player
					|| (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
					&& brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player);
			boolean angry = brain.hasMemoryValue(MemoryModuleType.ANGRY_AT)
					&& player.getUUID().equals(brain.getMemory(MemoryModuleType.ANGRY_AT).orElse(null));
			if (angry) {
				brain.eraseMemory(MemoryModuleType.ANGRY_AT);
			}
			if (mob.getLastHurtByMob() == player) {
				mob.setLastHurtByMob(null);
			}
			if (!chasing) {
				continue;
			}
			brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
			if (mob instanceof NeutralMob neutral) {
				neutral.stopBeingAngry();
			}
			mob.setTarget(null);
			mob.getNavigation().stop();
		}
	}
}
