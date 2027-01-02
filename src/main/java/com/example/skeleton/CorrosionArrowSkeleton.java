package com.example.skeleton;

import com.example.advancement.ModAdvancements;
import com.example.entity.CorrosionPlayerEntity;
import com.example.entity.CorrosionSkeletonEntity;
import com.example.mixin.RangedBowAttackGoalAccessor;
import com.example.threat.ThreatScale;
import com.example.threat.ThreatTable;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Parched;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.Stray;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.Vec3;
import com.example.EvolvingThreats;

/**
 * Rare skeleton whose arrows oxidize the player's armor.
 * Leather is immune. Milk does not wash Corrosion off: this is rust, not a potion.
 */
public final class CorrosionArrowSkeleton {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — no new corrosion skeletons, the command does not spawn them. */
	public static final boolean ENABLED = true;

	/**
	 * Chance (0.0–1.0) on day 20, when this skeleton first appears.
	 * 0.005 = 0.5%, one in two hundred. GROWING: rises until day 100. Moon shifts it.
	 */
	public static final float SPAWN_CHANCE_START = 0.005f;

	/**
	 * Chance (0.0–1.0) on day 100. 0.0125 = 1.25%, one in eighty.
	 * 0 = command only.
	 */
	public static final float SPAWN_CHANCE = 0.0125f;

	/**
	 * How far it shoots, in blocks. Vanilla skeleton 15. Fast bow 30. Sniper 128.
	 * 32 = a bit farther than the fast bow. Raise it and the player is hit from farther away.
	 */
	public static final float ATTACK_RANGE_BLOCKS = 32.0f;

	/**
	 * How far it notices the player, in blocks. Must be longer than the bow range.
	 * 40 = a little past 32.
	 */
	public static final double FOLLOW_RANGE = 40.0;

	/**
	 * Arrow speed. Vanilla skeleton 1.6. Fast bow 2.4.
	 * 2.4 = the arrow reaches 32 blocks instead of dropping into the dirt.
	 */
	public static final float ARROW_SPEED = 2.4f;

	/**
	 * Arrow scatter. Vanilla hard difficulty is about 2. Sniper is 0.15.
	 * 1.5 = fairly accurate at 32 blocks, still possible to sidestep. 0 = always on target.
	 * 6 = like a normal skeleton on normal difficulty, many misses at this range.
	 */
	public static final float INACCURACY = 1.5f;

	/**
	 * Random health on spawn, both ends included. Ordinary skeletons in this mod roll 20–40.
	 * 35 and 50 = 17.5 to 25 hearts. A small corrosion skeleton uses this too, not the small 10–16.
	 */
	public static final int HEALTH_MIN = 35;
	public static final int HEALTH_MAX = 50;

	/** Corrosion I duration, seconds. A new hit refreshes the timer. */
	public static final int DURATION_I_SECONDS = 6;

	/** Corrosion II duration, seconds. */
	public static final int DURATION_II_SECONDS = 9;

	/** Corrosion III duration, seconds. Longest of the three. */
	public static final int DURATION_III_SECONDS = 12;

	/**
	 * Seconds of Corrosion III that destroy a full set with no Unbreaking.
	 * Level II takes 1.5× as long. Level I takes 2× as long.
	 * Raise a number and that material lasts longer under the same effect.
	 */
	public static final float GOLD_SECONDS_III = 10.0f;
	public static final float COPPER_SECONDS_III = 14.0f;
	public static final float IRON_SECONDS_III = 18.0f;
	public static final float DIAMOND_SECONDS_III = 24.0f;
	public static final float NETHERITE_SECONDS_III = 36.0f;

	/**
	 * Turtle shell is not leather, so it oxidizes. No separate author number was given.
	 * 20 = between iron 18 and diamond 24 at Corrosion III.
	 */
	public static final float TURTLE_SECONDS_III = 20.0f;

	/**
	 * Unbreaking I / II / III stretch the time until the piece breaks.
	 * 1.25 / 1.50 / 2.00 = +25% / +50% / +100%. 1.0 = Unbreaking does nothing.
	 */
	public static final float UNBREAKING_I_TIME = 1.25f;
	public static final float UNBREAKING_II_TIME = 1.50f;
	public static final float UNBREAKING_III_TIME = 2.00f;

	/**
	 * Fraction of the shield's maximum durability removed by one blocked corrosion arrow.
	 * 0.25 = a quarter. A fresh shield breaks on the 4th block if Unbreaking is absent.
	 * Vanilla chip from blocking still happens on top of this.
	 */
	public static final float SHIELD_BLOCK_FRACTION = 0.25f;

	/** How often armor loses durability while Corrosion is active. 20 ticks = 1 second. */
	public static final int DRAIN_INTERVAL_TICKS = 20;

	/**
	 * Tools and weapons in the hotbar break this much faster than armor of the same material.
	 * 0.5 = twice as fast: iron sword about 9 seconds of Corrosion III, diamond sword about 12.
	 * 1.0 = same time as armor. 0.25 = four times faster.
	 */
	public static final float HOTBAR_TIME_FACTOR = 0.5f;

	/** Shortest pause between hiss + crack sounds, seconds. */
	public static final int SOUND_INTERVAL_MIN_SECONDS = 3;

	/** Longest pause between hiss + crack sounds, seconds. */
	public static final int SOUND_INTERVAL_MAX_SECONDS = 4;

	/** Green dust trail behind the arrow. RGB 0x55FF55. */
	public static final int TRAIL_COLOR = 0x55FF55;
	public static final float TRAIL_SCALE = 1.0f;

	// ========================================================================

	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
	};

	/** Hotbar slots 0–8. Remainders sit after the four armor slots. */
	private static final int HOTBAR_SIZE = 9;
	private static final int HOTBAR_REMAINDER_OFFSET = 4;

	private static final float VANILLA_ARROW_SPEED = 1.6f;
	private static final float VANILLA_ARC = 0.2f;

	public static Holder<MobEffect> CORROSION;

	private CorrosionArrowSkeleton() {
	}

	public static void register() {
		ResourceKey<MobEffect> key = ResourceKey.create(Registries.MOB_EFFECT, EvolvingThreats.id("corrosion"));
		CORROSION = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, key, new CorrosionEffect());
	}

	public static boolean isCorrosion(AbstractSkeleton skeleton) {
		return ENABLED
				&& skeleton instanceof CorrosionSkeletonEntity data
				&& data.evolvingthreats$getCorrosionLevel() > 0;
	}

	public static int levelOf(AbstractSkeleton skeleton) {
		if (!(skeleton instanceof CorrosionSkeletonEntity data)) {
			return 0;
		}
		return data.evolvingthreats$getCorrosionLevel();
	}

	/**
	 * Roll spawn chance and a random Corrosion level I–III, equally.
	 * Command spawn sets the level first: then this keeps it.
	 */
	public static boolean tryRoll(AbstractSkeleton skeleton) {
		if (!ENABLED || !(skeleton instanceof CorrosionSkeletonEntity data)) {
			return false;
		}
		if (!(skeleton.level() instanceof ServerLevel)) {
			return false;
		}
		if (!com.example.extended.ExtendedFeatures.enabled(skeleton.level())
				&& data.evolvingthreats$getCorrosionLevel() <= 0) {
			return false;
		}
		if (!canBeCorrosion(skeleton)) {
			return false;
		}
		if (data.evolvingthreats$getCorrosionLevel() > 0) {
			applyHealth(skeleton);
			return true;
		}
		float chance = ThreatScale.growingChanceFromDay(
				skeleton.level(),
				ThreatTable.CORROSION_ARROW_DAY,
				SPAWN_CHANCE_START,
				SPAWN_CHANCE);
		if (chance <= 0.0f || skeleton.getRandom().nextFloat() >= chance) {
			return false;
		}
		data.evolvingthreats$setCorrosionLevel(1 + skeleton.getRandom().nextInt(3));
		applyHealth(skeleton);
		return true;
	}

	/** Overwrites the ordinary 20–40 roll and the small skeleton 10–16. */
	public static void applyHealth(AbstractSkeleton skeleton) {
		if (!isCorrosion(skeleton)) {
			return;
		}
		int low = Math.min(HEALTH_MIN, HEALTH_MAX);
		int high = Math.max(HEALTH_MIN, HEALTH_MAX);
		int health = low + skeleton.getRandom().nextInt(high - low + 1);
		var maxHealth = skeleton.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			maxHealth.setBaseValue(health);
			skeleton.setHealth(health);
		}
	}

	public static boolean canBeCorrosion(AbstractSkeleton skeleton) {
		return skeleton instanceof Skeleton || skeleton instanceof Stray || skeleton instanceof Parched;
	}

	public static void ensureBow(AbstractSkeleton skeleton) {
		if (!isCorrosion(skeleton)) {
			return;
		}
		if (!skeleton.getMainHandItem().is(Items.BOW)) {
			skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		}
	}

	/** Flame is forbidden on this bow. Power, Unbreaking and Punch stay. */
	public static void stripFlame(AbstractSkeleton skeleton) {
		if (!isCorrosion(skeleton) || skeleton.level().isClientSide()) {
			return;
		}
		var flame = skeleton.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FLAME);
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND }) {
			ItemStack stack = skeleton.getItemBySlot(slot);
			if (!stack.is(Items.BOW)) {
				continue;
			}
			if (EnchantmentHelper.getItemEnchantmentLevel(flame, stack) <= 0) {
				continue;
			}
			EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.removeIf(holder -> holder.equals(flame)));
			skeleton.setItemSlot(slot, stack);
		}
	}

	public static void apply(AbstractSkeleton skeleton, RangedBowAttackGoal<?> bowGoal) {
		if (!isCorrosion(skeleton)) {
			return;
		}
		var follow = skeleton.getAttribute(Attributes.FOLLOW_RANGE);
		if (follow != null) {
			follow.setBaseValue(FOLLOW_RANGE);
		}
		float range = Math.max(1.0f, ATTACK_RANGE_BLOCKS);
		((RangedBowAttackGoalAccessor) bowGoal).evolvingthreats$setAttackRadiusSqr(range * range);
	}

	public static float arrowArc() {
		if (ARROW_SPEED <= 0.01f) {
			return VANILLA_ARC;
		}
		return (float) (VANILLA_ARC * Math.pow(VANILLA_ARROW_SPEED / ARROW_SPEED, 1.25));
	}

	/** Green trail. Called from the arrow tick on the server. */
	public static void trail(AbstractArrow arrow) {
		if (!ENABLED || !(arrow.level() instanceof ServerLevel level)) {
			return;
		}
		if (!fromCorrosionSkeleton(arrow)) {
			return;
		}
		level.sendParticles(
				new DustParticleOptions(TRAIL_COLOR, TRAIL_SCALE),
				arrow.getX(),
				arrow.getY(),
				arrow.getZ(),
				2,
				0.02,
				0.02,
				0.02,
				0.0);
	}

	/** Arrow already hurt the player. A shield block never reaches here. */
	public static void onArrowHit(AbstractArrow arrow, Player player) {
		if (!ENABLED || player.level().isClientSide() || player.hasInfiniteMaterials() || player.isSpectator()) {
			return;
		}
		int level = corrosionLevelOf(arrow);
		if (level <= 0) {
			return;
		}
		applyEffect(player, level);
		if (player instanceof ServerPlayer serverPlayer) {
			ModAdvancements.onCorrosionHit(serverPlayer);
		}
	}

	/** Shield already blocked. Player stays clean; the shield loses a quarter of its bar. */
	public static void onShieldBlock(Player player, DamageSource source) {
		if (!ENABLED || player.level().isClientSide() || player.hasInfiniteMaterials()) {
			return;
		}
		if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || corrosionLevelOf(arrow) <= 0) {
			return;
		}
		ItemStack shield = player.getItemBlockingWith();
		if (shield == null || shield.isEmpty() || !shield.is(Items.SHIELD) || !shield.isDamageableItem()) {
			return;
		}
		int max = shield.getMaxDamage();
		if (max <= 0) {
			return;
		}
		float loss = max * SHIELD_BLOCK_FRACTION / unbreakingTime(shield, player);
		int whole = Math.max(1, Math.round(loss));
		EquipmentSlot slot = player.getUsedItemHand() == InteractionHand.OFF_HAND
				? EquipmentSlot.OFFHAND
				: EquipmentSlot.MAINHAND;
		damageStack(player, shield, slot, whole);
	}

	/** Once per player tick. Drains armor while Corrosion is on. */
	public static void tickPlayer(Player player) {
		if (!ENABLED || player.level().isClientSide() || !(player instanceof CorrosionPlayerEntity data)) {
			return;
		}
		if (player.hasInfiniteMaterials() || CORROSION == null || !player.hasEffect(CORROSION)) {
			data.evolvingthreats$clearCorrosionDrain();
			return;
		}
		long now = player.level().getGameTime();
		long next = data.evolvingthreats$getCorrosionNextDrain();
		if (next <= 0L) {
			data.evolvingthreats$setCorrosionNextDrain(now + DRAIN_INTERVAL_TICKS);
		} else if (now >= next) {
			data.evolvingthreats$setCorrosionNextDrain(now + DRAIN_INTERVAL_TICKS);
			MobEffectInstance effect = player.getEffect(CORROSION);
			if (effect != null) {
				int level = effect.getAmplifier() + 1;
				drainArmor(player, data, level);
				drainHotbar(player, data, level);
			}
		}
		maybePlaySounds(player, data, now);
	}

	public static void spawn(ServerLevel level, Vec3 pos, LivingEntity lookAt, int corrosionLevel) {
		if (!ENABLED) {
			return;
		}
		AbstractSkeleton skeleton = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
		if (skeleton == null) {
			return;
		}
		float yaw = lookAt == null ? level.getRandom().nextFloat() * 360.0f : faceYaw(pos, lookAt);
		skeleton.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		int marked = corrosionLevel <= 0 ? 1 + level.getRandom().nextInt(3) : Math.clamp(corrosionLevel, 1, 3);
		if (skeleton instanceof CorrosionSkeletonEntity data) {
			data.evolvingthreats$setCorrosionLevel(marked);
		}
		skeleton.finalizeSpawn(
				level,
				level.getCurrentDifficultyAt(skeleton.blockPosition()),
				EntitySpawnReason.COMMAND,
				null);
		ensureBow(skeleton);
		stripFlame(skeleton);
		if (lookAt != null) {
			skeleton.setTarget(lookAt);
		}
		level.addFreshEntity(skeleton);
	}

	private static void applyEffect(Player player, int level) {
		if (CORROSION == null) {
			return;
		}
		int amplifier = Math.clamp(level, 1, 3) - 1;
		int ticks = durationSeconds(level) * 20;
		MobEffectInstance current = player.getEffect(CORROSION);
		if (current != null && current.getAmplifier() > amplifier) {
			amplifier = current.getAmplifier();
			ticks = Math.max(current.getDuration(), ticks);
		}
		player.addEffect(new MobEffectInstance(CORROSION, ticks, amplifier, false, true, true));
		if (player instanceof CorrosionPlayerEntity data) {
			long now = player.level().getGameTime();
			if (data.evolvingthreats$getCorrosionNextDrain() <= 0L) {
				data.evolvingthreats$setCorrosionNextDrain(now + DRAIN_INTERVAL_TICKS);
			}
			if (data.evolvingthreats$getCorrosionNextSound() <= 0L) {
				playCorrosionSounds(player);
				data.evolvingthreats$setCorrosionNextSound(now + nextSoundDelay(player));
			}
		}
	}

	private static void maybePlaySounds(Player player, CorrosionPlayerEntity data, long now) {
		long next = data.evolvingthreats$getCorrosionNextSound();
		if (next <= 0L) {
			data.evolvingthreats$setCorrosionNextSound(now + nextSoundDelay(player));
			return;
		}
		if (now < next) {
			return;
		}
		playCorrosionSounds(player);
		data.evolvingthreats$setCorrosionNextSound(now + nextSoundDelay(player));
	}

	private static int nextSoundDelay(Player player) {
		int min = Math.max(1, SOUND_INTERVAL_MIN_SECONDS);
		int max = Math.max(min, SOUND_INTERVAL_MAX_SECONDS);
		int seconds = min + player.getRandom().nextInt(max - min + 1);
		return seconds * 20;
	}

	/** Hiss of acid, then the crack of gear. Not every drain second: that would spam. */
	private static void playCorrosionSounds(Player player) {
		player.level().playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.FIRE_EXTINGUISH,
				SoundSource.PLAYERS,
				0.55f,
				1.35f);
		player.level().playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.ITEM_BREAK.value(),
				SoundSource.PLAYERS,
				0.7f,
				0.75f);
	}

	private static void drainArmor(Player player, CorrosionPlayerEntity data, int level) {
		for (int i = 0; i < ARMOR_SLOTS.length; i++) {
			EquipmentSlot slot = ARMOR_SLOTS[i];
			ItemStack armor = player.getItemBySlot(slot);
			if (!canOxidize(armor)) {
				data.evolvingthreats$setCorrosionRemainder(i, 0.0f);
				continue;
			}
			int max = armor.getMaxDamage();
			float seconds = secondsToBreak(armor, level) * unbreakingTime(armor, player);
			if (max <= 0 || seconds <= 0.01f) {
				continue;
			}
			float remainder = data.evolvingthreats$getCorrosionRemainder(i) + (max / seconds);
			int whole = (int) remainder;
			data.evolvingthreats$setCorrosionRemainder(i, remainder - whole);
			if (whole > 0) {
				damageStack(player, armor, slot, whole);
			}
		}
	}

	private static void drainHotbar(Player player, CorrosionPlayerEntity data, int level) {
		var inventory = player.getInventory();
		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			int remainderIndex = HOTBAR_REMAINDER_OFFSET + slot;
			ItemStack stack = inventory.getItem(slot);
			if (!canOxidizeHotbar(stack)) {
				data.evolvingthreats$setCorrosionRemainder(remainderIndex, 0.0f);
				continue;
			}
			int max = stack.getMaxDamage();
			float seconds = secondsToBreak(stack, level) * unbreakingTime(stack, player) * HOTBAR_TIME_FACTOR;
			if (max <= 0 || seconds <= 0.01f) {
				continue;
			}
			float remainder = data.evolvingthreats$getCorrosionRemainder(remainderIndex) + (max / seconds);
			int whole = (int) remainder;
			data.evolvingthreats$setCorrosionRemainder(remainderIndex, remainder - whole);
			if (whole > 0) {
				damageHotbarStack(player, slot, stack, whole);
			}
		}
	}

	private static boolean canOxidize(ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageableItem() || isLeather(stack)) {
			return false;
		}
		return secondsToBreak(stack, 3) > 0.0f;
	}

	/** Tools and weapons in the hotbar. Armor, shield, food and blocks stay as they are. */
	private static boolean canOxidizeHotbar(ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageableItem() || !isToolOrWeapon(stack)) {
			return false;
		}
		return secondsToBreak(stack, 3) > 0.0f;
	}

	private static boolean isToolOrWeapon(ItemStack stack) {
		return stack.is(ItemTags.SWORDS)
				|| stack.is(ItemTags.AXES)
				|| stack.is(ItemTags.PICKAXES)
				|| stack.is(ItemTags.SHOVELS)
				|| stack.is(ItemTags.HOES)
				|| stack.is(ItemTags.SPEARS)
				|| stack.is(Items.BOW)
				|| stack.is(Items.CROSSBOW)
				|| stack.is(Items.TRIDENT)
				|| stack.is(Items.MACE)
				|| stack.is(Items.SHEARS)
				|| stack.is(Items.FLINT_AND_STEEL)
				|| stack.is(Items.FISHING_ROD)
				|| stack.is(Items.BRUSH);
	}

	private static boolean isLeather(ItemStack stack) {
		Item item = stack.getItem();
		return item == Items.LEATHER_HELMET
				|| item == Items.LEATHER_CHESTPLATE
				|| item == Items.LEATHER_LEGGINGS
				|| item == Items.LEATHER_BOOTS;
	}

	/** Seconds of this Corrosion level that empty a full-durability piece. 0 = does not oxidize. */
	private static float secondsToBreak(ItemStack stack, int level) {
		float iii = materialSecondsIii(stack);
		if (iii <= 0.0f) {
			return 0.0f;
		}
		if (level <= 1) {
			return iii * 2.0f;
		}
		if (level == 2) {
			return iii * 1.5f;
		}
		return iii;
	}

	private static float materialSecondsIii(ItemStack stack) {
		Item item = stack.getItem();
		if (item == Items.GOLDEN_HELMET || item == Items.GOLDEN_CHESTPLATE
				|| item == Items.GOLDEN_LEGGINGS || item == Items.GOLDEN_BOOTS) {
			return GOLD_SECONDS_III;
		}
		if (item == Items.COPPER_HELMET || item == Items.COPPER_CHESTPLATE
				|| item == Items.COPPER_LEGGINGS || item == Items.COPPER_BOOTS) {
			return COPPER_SECONDS_III;
		}
		if (item == Items.IRON_HELMET || item == Items.IRON_CHESTPLATE
				|| item == Items.IRON_LEGGINGS || item == Items.IRON_BOOTS
				|| item == Items.CHAINMAIL_HELMET || item == Items.CHAINMAIL_CHESTPLATE
				|| item == Items.CHAINMAIL_LEGGINGS || item == Items.CHAINMAIL_BOOTS) {
			return IRON_SECONDS_III;
		}
		if (item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE
				|| item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS) {
			return DIAMOND_SECONDS_III;
		}
		if (item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE
				|| item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS) {
			return NETHERITE_SECONDS_III;
		}
		if (item == Items.TURTLE_HELMET) {
			return TURTLE_SECONDS_III;
		}
		return toolSecondsIii(stack);
	}

	/** Base Corrosion III time for a hotbar tool, before the hotbar speed factor. Wood and stone stay whole. */
	private static float toolSecondsIii(ItemStack stack) {
		Item item = stack.getItem();
		if (isWoodenTool(item) || isStoneTool(item) || item == Items.BOW || item == Items.CROSSBOW
				|| item == Items.FISHING_ROD || item == Items.BRUSH) {
			return 0.0f;
		}
		if (isCopperTool(item)) {
			return COPPER_SECONDS_III;
		}
		if (isGoldenTool(item)) {
			return GOLD_SECONDS_III;
		}
		if (isIronTool(item) || item == Items.SHEARS || item == Items.FLINT_AND_STEEL
				|| item == Items.TRIDENT || item == Items.MACE) {
			return IRON_SECONDS_III;
		}
		if (isDiamondTool(item)) {
			return DIAMOND_SECONDS_III;
		}
		if (isNetheriteTool(item)) {
			return NETHERITE_SECONDS_III;
		}
		return 0.0f;
	}

	private static boolean isWoodenTool(Item item) {
		return item == Items.WOODEN_SWORD || item == Items.WOODEN_AXE || item == Items.WOODEN_PICKAXE
				|| item == Items.WOODEN_SHOVEL || item == Items.WOODEN_HOE || item == Items.WOODEN_SPEAR;
	}

	private static boolean isStoneTool(Item item) {
		return item == Items.STONE_SWORD || item == Items.STONE_AXE || item == Items.STONE_PICKAXE
				|| item == Items.STONE_SHOVEL || item == Items.STONE_HOE || item == Items.STONE_SPEAR;
	}

	private static boolean isCopperTool(Item item) {
		return item == Items.COPPER_SWORD || item == Items.COPPER_AXE || item == Items.COPPER_PICKAXE
				|| item == Items.COPPER_SHOVEL || item == Items.COPPER_HOE || item == Items.COPPER_SPEAR;
	}

	private static boolean isGoldenTool(Item item) {
		return item == Items.GOLDEN_SWORD || item == Items.GOLDEN_AXE || item == Items.GOLDEN_PICKAXE
				|| item == Items.GOLDEN_SHOVEL || item == Items.GOLDEN_HOE || item == Items.GOLDEN_SPEAR;
	}

	private static boolean isIronTool(Item item) {
		return item == Items.IRON_SWORD || item == Items.IRON_AXE || item == Items.IRON_PICKAXE
				|| item == Items.IRON_SHOVEL || item == Items.IRON_HOE || item == Items.IRON_SPEAR;
	}

	private static boolean isDiamondTool(Item item) {
		return item == Items.DIAMOND_SWORD || item == Items.DIAMOND_AXE || item == Items.DIAMOND_PICKAXE
				|| item == Items.DIAMOND_SHOVEL || item == Items.DIAMOND_HOE || item == Items.DIAMOND_SPEAR;
	}

	private static boolean isNetheriteTool(Item item) {
		return item == Items.NETHERITE_SWORD || item == Items.NETHERITE_AXE || item == Items.NETHERITE_PICKAXE
				|| item == Items.NETHERITE_SHOVEL || item == Items.NETHERITE_HOE || item == Items.NETHERITE_SPEAR;
	}

	private static void damageHotbarStack(Player player, int slot, ItemStack stack, int loss) {
		int max = stack.getMaxDamage();
		if (max <= 0 || loss <= 0) {
			return;
		}
		int next = stack.getDamageValue() + loss;
		if (player instanceof ServerPlayer serverPlayer) {
			CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(serverPlayer, stack, Math.min(next, max));
		}
		if (next >= max) {
			player.getInventory().setItem(slot, ItemStack.EMPTY);
		} else {
			stack.setDamageValue(next);
			player.getInventory().setItem(slot, stack);
		}
	}

	private static float unbreakingTime(ItemStack stack, Player player) {
		if (player.level().isClientSide()) {
			return 1.0f;
		}
		var holder = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
		int level = EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
		if (level >= 3) {
			return UNBREAKING_III_TIME;
		}
		if (level == 2) {
			return UNBREAKING_II_TIME;
		}
		if (level == 1) {
			return UNBREAKING_I_TIME;
		}
		return 1.0f;
	}

	private static void damageStack(Player player, ItemStack stack, EquipmentSlot slot, int loss) {
		int max = stack.getMaxDamage();
		if (max <= 0 || loss <= 0) {
			return;
		}
		int next = stack.getDamageValue() + loss;
		if (player instanceof ServerPlayer serverPlayer) {
			CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(serverPlayer, stack, Math.min(next, max));
		}
		if (next >= max) {
			ItemStack broken = stack.copy();
			player.setItemSlot(slot, ItemStack.EMPTY);
			player.onEquippedItemBroken(broken, slot);
		} else {
			stack.setDamageValue(next);
			player.setItemSlot(slot, stack);
		}
	}

	private static boolean fromCorrosionSkeleton(AbstractArrow arrow) {
		return corrosionLevelOf(arrow) > 0;
	}

	private static int corrosionLevelOf(AbstractArrow arrow) {
		Entity owner = arrow.getOwner();
		if (owner instanceof AbstractSkeleton skeleton) {
			return isCorrosion(skeleton) ? levelOf(skeleton) : 0;
		}
		return 0;
	}

	private static int durationSeconds(int level) {
		return switch (level) {
			case 1 -> DURATION_I_SECONDS;
			case 2 -> DURATION_II_SECONDS;
			default -> DURATION_III_SECONDS;
		};
	}

	private static float faceYaw(Vec3 from, LivingEntity lookAt) {
		double dx = lookAt.getX() - from.x;
		double dz = lookAt.getZ() - from.z;
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
	}
}
