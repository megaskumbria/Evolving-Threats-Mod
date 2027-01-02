package com.example.ghast;

import com.example.entity.FastGhastEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Rare ghast. Looks like a normal ghast. Every fireball flies much faster.
 * Explosion, damage, fire, and deflecting stay vanilla.
 */
public final class FastGhast {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — no new fast ghasts, the command does not spawn them. */
	public static final boolean ENABLED = true;

	/**
	 * Chance (0.0–1.0) that a ghast becomes a fast shooter.
	 * 0.05 = 5%, one in twenty. FIXED from day 0: days and the moon do not change it.
	 * 0 = command only.
	 */
	public static final float SPAWN_CHANCE = 0.05f;

	/**
	 * How many times faster the fireball flies. Vanilla ghast ball uses acceleration 0.1.
	 * 4 = four times faster: hard to dodge and hard to hit back.
	 * 2 = still clearly faster. 6 = almost instant.
	 */
	public static final double SPEED_MULTIPLIER = 4.0;

	// ========================================================================

	private FastGhast() {
	}

	public static boolean isFast(Ghast ghast) {
		return ENABLED
				&& ghast instanceof FastGhastEntity data
				&& data.evolvingthreats$isFastGhast();
	}

	/** Spawn roll. Command spawn sets the mark first: then this keeps it. */
	public static void rollOnSpawn(Ghast ghast, EntitySpawnReason reason) {
		if (!ENABLED || !(ghast instanceof FastGhastEntity data)) {
			return;
		}
		if (data.evolvingthreats$isFastGhast()) {
			return;
		}
		if (reason == EntitySpawnReason.COMMAND) {
			return;
		}
		if (SPAWN_CHANCE <= 0.0f || ghast.getRandom().nextFloat() >= SPAWN_CHANCE) {
			return;
		}
		data.evolvingthreats$setFastGhast(true);
	}

	/** Called when a large fireball is created. Only this ghast's shots get faster. */
	public static void boostFireball(LargeFireball fireball) {
		if (!ENABLED || SPEED_MULTIPLIER <= 1.0) {
			return;
		}
		if (!(fireball.getOwner() instanceof Ghast ghast) || !isFast(ghast)) {
			return;
		}
		fireball.accelerationPower *= SPEED_MULTIPLIER;
		fireball.setDeltaMovement(fireball.getDeltaMovement().scale(SPEED_MULTIPLIER));
	}

	public static @Nullable Ghast spawn(ServerLevel level, Vec3 pos, @Nullable LivingEntity lookAt) {
		if (!ENABLED) {
			return null;
		}
		Ghast ghast = EntityTypes.GHAST.create(level, EntitySpawnReason.COMMAND);
		if (ghast == null) {
			return null;
		}
		float yaw = lookAt == null ? level.getRandom().nextFloat() * 360.0f : faceYaw(pos, lookAt);
		ghast.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		if (ghast instanceof FastGhastEntity data) {
			data.evolvingthreats$setFastGhast(true);
		}
		ghast.finalizeSpawn(
				level,
				level.getCurrentDifficultyAt(ghast.blockPosition()),
				EntitySpawnReason.COMMAND,
				null);
		if (lookAt != null) {
			ghast.setTarget(lookAt);
		}
		level.addFreshEntity(ghast);
		return ghast;
	}

	private static float faceYaw(Vec3 from, LivingEntity lookAt) {
		double dx = lookAt.getX() - from.x;
		double dz = lookAt.getZ() - from.z;
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
	}
}
