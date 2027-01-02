package com.example.infight;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/**
 * Hostile mobs still take damage from each other, but a stray hit does not start a fight.
 * Vanilla remembers the attacker ({@code setLastHurtByMob} / Hurt By) and the victim
 * switches target to whoever hit them — a skeleton arrow into a zombie is the usual case.
 *
 * <p>FIXED: always on from day 0. Days and the moon do not change it.
 * Iron golems, wolves, and other non-hostile mobs still fight back as in vanilla.
 */
public final class MobInfighting {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * false — restore vanilla revenge: a zombie hit by a skeleton arrow attacks the skeleton.
	 * true — hostile mobs ignore hits from other hostile mobs when choosing a fight.
	 * Damage still lands either way.
	 */
	public static final boolean ENABLED = true;

	// ===========================================================================

	private MobInfighting() {
	}

	/**
	 * True when this hit should not provoke a fight.
	 * Both sides must be hostile ({@link Enemy}): zombies, skeletons, creepers, spiders,
	 * witches, piglins, hoglins, slimes, and the mod's hostile golem / floating tool.
	 */
	public static boolean ignoreRevenge(@Nullable LivingEntity victim, @Nullable Entity attacker) {
		if (!ENABLED || victim == null || attacker == null || victim == attacker) {
			return false;
		}
		return victim instanceof Enemy && attacker instanceof Enemy;
	}

	/** Same check, using the living attacker stored on the damage source (skeleton for an arrow). */
	public static boolean ignoreRevenge(@Nullable LivingEntity victim, @Nullable DamageSource source) {
		if (source == null) {
			return false;
		}
		return ignoreRevenge(victim, source.getEntity());
	}
}
