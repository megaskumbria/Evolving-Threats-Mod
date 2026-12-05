package com.example.skeleton;

import com.example.advancement.AdvancementMoments;
import com.example.advancement.ModAdvancements;
import com.example.threat.ThreatScale;

import com.example.entity.TacticianSkeletonEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Normal skeletons and strays sometimes get a bow with Punch III–VIII.
 * Vanilla caps at II. This only knocks the player back farther; arrow damage is unchanged.
 * III and higher never drop. Punch I–II from normal enchants can still drop as before.
 * Captain (IV) and Basilisk (XX) have their own bows and skip this roll.
 */
public final class SkeletonPunchBow {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * Enable strong punch bows. false — new skeletons do not get III–VIII.
	 * Already given bows still never drop regardless of this flag.
	 */
	public static final boolean ENABLED = true;

	/**
	 * Chance (0.0–1.0) that a skeleton or stray who still holds a bow gets Punch III–VIII.
	 * 0.12 = 12% on day 100 at full moon. GROWING from day 0: about 1.2% at the start (one tenth).
	 * The moon shifts it. Rolled after normal enchants. Captain, escorts, and tactician skip this roll.
	 * 1.0 = every bow skeleton. 0 = never grant.
	 */
	public static final float CHANCE = 0.12f;

	/** Lowest strong Punch. 3 = III. Raise it and early skeletons skip the weak end of this roll. */
	public static final int PUNCH_LEVEL_MIN = 3;

	/**
	 * Highest strong Punch. 8 = VIII. The player flies farther than at VII.
	 * Command {@code /etpunch} spawns this level.
	 */
	public static final int PUNCH_LEVEL_MAX = 8;

	/** Punch V. Command {@code /etpunch v} spawns this level. */
	public static final int PUNCH_LEVEL_V = 5;

	/**
	 * How often levels III, IV, V, VI, VII, VIII are picked on day 0.
	 * 8, 2, 0, 0, 0, 0 = about 80% III and 20% IV. A 0 means that level does not appear yet.
	 * Raise a later number to meet that level from the first day.
	 */
	public static final double[] LEVEL_WEIGHTS_START = { 8, 2, 0, 0, 0, 0 };

	/**
	 * Same six levels on day 100 at full moon. Numbers are weights, not percents.
	 * 2, 4, 8, 10, 8, 6 = III is uncommon, VI is the most common, VIII is about one in six of these bows.
	 * Days and the moon blend START into END. A bigger END number makes that level show up more often late.
	 */
	public static final double[] LEVEL_WEIGHTS_END = { 2, 4, 8, 10, 8, 6 };

	/**
	 * Bows with Punch at this level or higher never drop.
	 * 3 = III through VIII never drop. Normal I–II (vanilla max) drop as before.
	 * Set 1 if no Punch bow should ever drop.
	 */
	public static final int MIN_LEVEL_THAT_NEVER_DROPS = 3;

	/**
	 * Punch this high grants the "Too far" advancement when the arrow hits.
	 * 5 = V, VI, VII and VIII. III and IV knock back less and do not count.
	 */
	public static final int ADVANCEMENT_MIN_LEVEL = 5;

	// ========================================================================

	private static final EquipmentSlot[] HANDS = { EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };

	private SkeletonPunchBow() {
	}

	/**
	 * Command spawn at position with this bow — no chance roll.
	 * level — from {@link #PUNCH_LEVEL_MIN} (III) to {@link #PUNCH_LEVEL_MAX} (VIII).
	 * false — could not create skeleton.
	 */
	public static boolean spawn(ServerLevel level, Vec3 pos, @Nullable LivingEntity lookAt, int punchLevel) {
		AbstractSkeleton skeleton = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
		if (skeleton == null) {
			return false;
		}
		float yaw = lookAt == null ? level.getRandom().nextFloat() * 360.0f : faceYaw(pos, lookAt);
		skeleton.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		skeleton.finalizeSpawn(
				level,
				level.getCurrentDifficultyAt(skeleton.blockPosition()),
				EntitySpawnReason.COMMAND,
				null);
		if (skeleton instanceof TacticianSkeletonEntity tactician && tactician.evolvingthreats$isTactician()) {
			tactician.evolvingthreats$setTactician(false);
			tactician.evolvingthreats$setBackItem(ItemStack.EMPTY);
			tactician.evolvingthreats$setMarkedPlayer(null);
			tactician.evolvingthreats$setMeleeUntil(0L);
		}
		giveBow(skeleton, punchLevel);
		if (lookAt != null) {
			skeleton.setTarget(lookAt);
		}
		level.addFreshEntity(skeleton);
		return true;
	}

	/** Puts a bow with the given Punch level in main hand. Never drops. */
	private static void giveBow(AbstractSkeleton skeleton, int punchLevel) {
		int level = Math.max(PUNCH_LEVEL_MIN, Math.min(PUNCH_LEVEL_MAX, punchLevel));
		ItemStack bow = new ItemStack(Items.BOW);
		var holder = skeleton.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PUNCH);
		EnchantmentHelper.updateEnchantments(bow, mutable -> mutable.set(holder, level));
		skeleton.setItemSlot(EquipmentSlot.MAINHAND, bow);
		skeleton.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
		skeleton.reassessWeaponGoal();
	}

	private static float faceYaw(Vec3 from, LivingEntity lookAt) {
		double dx = lookAt.getX() - from.x;
		double dz = lookAt.getZ() - from.z;
		return (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
	}

	/**
	 * End of skeleton loadout. If holding a bow and the roll succeeds — set Punch III–VIII.
	 * The level rises with the day. Other bow enchants (Power, Flame) remain.
	 */
	public static void tryApply(AbstractSkeleton skeleton) {
		if (!ENABLED || CHANCE <= 0.0f) {
			return;
		}
		EquipmentSlot slot = bowSlot(skeleton);
		if (slot == null
				|| skeleton.getRandom().nextFloat() >= ThreatScale.dangerousChance(skeleton.level(), CHANCE)) {
			return;
		}
		int level = rollLevel(skeleton);
		if (level <= 0) {
			return;
		}
		ItemStack bow = skeleton.getItemBySlot(slot);
		var holder = skeleton.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PUNCH);
		EnchantmentHelper.updateEnchantments(bow, mutable -> mutable.set(holder, level));
		skeleton.setItemSlot(slot, bow);
	}

	/**
	 * Before mob drops items. Bow may have moved hands during fight,
	 * so check both hands at death, not only spawn slot.
	 */
	public static void preventDrop(Mob mob) {
		var registry = mob.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var punch = registry.getOrThrow(Enchantments.PUNCH);
		int min = Math.max(1, MIN_LEVEL_THAT_NEVER_DROPS);
		for (EquipmentSlot slot : HANDS) {
			ItemStack stack = mob.getItemBySlot(slot);
			if (!stack.is(Items.BOW)) {
				continue;
			}
			if (EnchantmentHelper.getItemEnchantmentLevel(punch, stack) >= min) {
				mob.setDropChance(slot, 0.0f);
			}
		}
	}

	/** Arrow already hit. A shield block and Punch below {@link #ADVANCEMENT_MIN_LEVEL} do not count. */
	public static void onArrowHit(AbstractArrow arrow, Entity hit) {
		if (!(hit instanceof ServerPlayer player) || player.isBlocking()) {
			return;
		}
		if (!(arrow.getOwner() instanceof AbstractSkeleton skeleton)) {
			return;
		}
		if (AdvancementMoments.punchStrongEnough(highestPunch(skeleton), ADVANCEMENT_MIN_LEVEL)) {
			ModAdvancements.onHardPunch(player);
		}
	}

	/** Highest Punch on either hand. 0 = no Punch bow. */
	private static int highestPunch(AbstractSkeleton skeleton) {
		var punch = skeleton.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PUNCH);
		int best = 0;
		for (EquipmentSlot slot : HANDS) {
			best = Math.max(best, EnchantmentHelper.getItemEnchantmentLevel(punch, skeleton.getItemBySlot(slot)));
		}
		return best;
	}

	/** III on day 0 most of the time. By day 100 the weight has shifted up to VIII. */
	private static int rollLevel(AbstractSkeleton skeleton) {
		int index = ThreatScale.pickWeighted(
				skeleton.level(),
				skeleton.getRandom(),
				LEVEL_WEIGHTS_START,
				LEVEL_WEIGHTS_END);
		int level = PUNCH_LEVEL_MIN + index;
		if (level > PUNCH_LEVEL_MAX) {
			return PUNCH_LEVEL_MAX;
		}
		if (level < PUNCH_LEVEL_MIN) {
			return PUNCH_LEVEL_MIN;
		}
		return level;
	}

	private static @Nullable EquipmentSlot bowSlot(AbstractSkeleton skeleton) {
		if (skeleton.getMainHandItem().is(Items.BOW)) {
			return EquipmentSlot.MAINHAND;
		}
		if (skeleton.getOffhandItem().is(Items.BOW)) {
			return EquipmentSlot.OFFHAND;
		}
		return null;
	}
}
