package com.example;

import com.example.entity.SniperSkeletonEntity;
import com.example.entity.TacticianSkeletonEntity;
import com.example.entity.ZombieOverseerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Photo lineup for a screenshot. Commands: /etpose 1 .. /etpose 5.
 * These mobs do not spawn in the world by themselves. Threat scale does not change them.
 *
 * What the command does:
 * 1. Looks along the cursor, up to LOOK_RANGE_BLOCKS.
 * 2. Puts the mob in the empty cell next to the block you pointed at.
 * 3. Lets the mod dress a normal spawn, then replaces that gear with the pose kit.
 * 4. Freezes the mob, turns it toward the player, and stops sun fire.
 *
 * Pose kits:
 * 1 zombie — leather pants, wooden axe
 * 2 zombie — leather + copper, stone sword
 * 3 skeleton — iron chest, chain legs, enchanted bow, shield
 * 4 zombie — full iron, iron axe, shield
 * 5 skeleton — diamond + iron, enchanted sword and bow
 */
public final class PhotoPose {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * How far the cursor ray looks, in blocks.
	 * 48 = you can stand at the camera and point at a far cell for a wide shot.
	 * Smaller = you must walk closer to the cell. Larger = can place past a hill.
	 */
	public static final double LOOK_RANGE_BLOCKS = 48.0;

	/**
	 * How many times to throw the mob away and try again if the mod rolled a named special.
	 * Overseer, 700 IQ, and sniper would ruin the photo. 8 is enough; raise only if spawn keeps failing.
	 */
	public static final int SPECIAL_RETRY_LIMIT = 8;

	// ========================================================================

	/** Hidden mark on photo mobs. /kill @e[tag=etpose] removes the whole lineup. */
	public static final String TAG = "etpose";

	private PhotoPose() {
	}

	/**
	 * Spawns pose {@code slot} (1..5) on the cell the player is looking at.
	 * The mob stands still, faces the player, and does not burn.
	 *
	 * @return false if the cursor is not on a block, or a special mob kept rolling
	 */
	public static boolean spawn(ServerPlayer player, int slot) {
		if (slot < 1 || slot > 5) {
			return false;
		}
		ServerLevel level = player.level();
		// Where the feet go. Null = looking at sky, or the block is farther than LOOK_RANGE_BLOCKS.
		Vec3 stand = lookStandPos(player, level);
		if (stand == null) {
			return false;
		}
		for (int attempt = 0; attempt < SPECIAL_RETRY_LIMIT; attempt++) {
			Mob mob = create(level, slot);
			if (mob == null) {
				return false;
			}
			// Put him on the cell and turn him toward the player before the spawn rolls.
			placeAndFreeze(mob, stand, player);
			// Same spawn path as /summon: the mod still rolls random gear, potions, baby, small skeleton.
			mob.finalizeSpawn(
					level,
					level.getCurrentDifficultyAt(mob.blockPosition()),
					EntitySpawnReason.COMMAND,
					null);
			if (isUnwantedSpecial(mob)) {
				// Never entered the world. Throw this roll away and try a plain mob again.
				mob.discard();
				continue;
			}
			// Wipe the random kit and put the photo kit on.
			dress(level, mob, slot);
			freezeForPhoto(mob, player);
			level.addFreshEntity(mob);
			return true;
		}
		return false;
	}

	/**
	 * Empty cell next to the block face under the cursor.
	 * Looking at the top of a block puts the mob standing on that block.
	 * Null = looking at sky or too far.
	 */
	private static @Nullable Vec3 lookStandPos(ServerPlayer player, ServerLevel level) {
		Vec3 from = player.getEyePosition();
		Vec3 to = from.add(player.getLookAngle().scale(LOOK_RANGE_BLOCKS));
		BlockHitResult hit = level.clip(new ClipContext(
				from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		// The hit block is solid. The next cell on the face you pointed at is where the mob stands.
		BlockPos stand = hit.getBlockPos().relative(hit.getDirection());
		return new Vec3(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
	}

	/** Slots 3 and 5 are skeletons. Slots 1, 2, and 4 are zombies. */
	private static @Nullable Mob create(ServerLevel level, int slot) {
		boolean skeleton = slot == 3 || slot == 5;
		return skeleton
				? EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND)
				: EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
	}

	/** Feet in the middle of the cell. Yaw already faces the player, pitch looks at the horizon. */
	private static void placeAndFreeze(Mob mob, Vec3 stand, ServerPlayer player) {
		float yaw = faceYaw(stand, player);
		mob.snapTo(stand.x, stand.y, stand.z, yaw, 0.0f);
	}

	/** Named specials change the look. Photo needs a plain zombie or skeleton. */
	private static boolean isUnwantedSpecial(Mob mob) {
		if (mob instanceof ZombieOverseerEntity overseer && overseer.evolvingthreats$isOverseer()) {
			return true;
		}
		if (mob instanceof TacticianSkeletonEntity tactician && tactician.evolvingthreats$isTactician()) {
			return true;
		}
		return mob instanceof SniperSkeletonEntity sniper && sniper.evolvingthreats$isSniper();
	}

	/**
	 * After the mod spawn: adult size, no chicken, no name, no potion particles, then the pose kit.
	 * Change the items in the switch if a photo slot should wear something else.
	 */
	private static void dress(ServerLevel level, Mob mob, int slot) {
		if (mob instanceof Zombie zombie) {
			// Vanilla sometimes rolls a baby. Photo needs a full-size zombie.
			zombie.setBaby(false);
		}
		if (mob instanceof Skeleton skeleton) {
			// The mod can shrink a skeleton to half size. 1.0 = normal height.
			var scale = skeleton.getAttribute(Attributes.SCALE);
			if (scale != null) {
				scale.setBaseValue(1.0);
			}
		}
		if (mob.isPassenger()) {
			Entity vehicle = mob.getVehicle();
			mob.stopRiding();
			if (vehicle != null) {
				vehicle.discard();
			}
		}
		mob.setCustomName(null);
		mob.removeAllEffects();
		clearGear(mob);
		switch (slot) {
			case 1 -> {
				// Weak zombie: pants and a wooden axe, nothing else.
				wear(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS);
				hold(mob, EquipmentSlot.MAINHAND, Items.WOODEN_AXE);
			}
			case 2 -> {
				wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET);
				wear(mob, EquipmentSlot.CHEST, Items.COPPER_CHESTPLATE);
				wear(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS);
				wear(mob, EquipmentSlot.FEET, Items.COPPER_BOOTS);
				hold(mob, EquipmentSlot.MAINHAND, Items.STONE_SWORD);
			}
			case 3 -> {
				wear(mob, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
				wear(mob, EquipmentSlot.LEGS, Items.CHAINMAIL_LEGGINGS);
				hold(mob, EquipmentSlot.MAINHAND, enchanted(level, Items.BOW, Enchantments.POWER, 4, Enchantments.FLAME, 1));
				hold(mob, EquipmentSlot.OFFHAND, Items.SHIELD);
			}
			case 4 -> {
				wear(mob, EquipmentSlot.HEAD, Items.IRON_HELMET);
				wear(mob, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
				wear(mob, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
				wear(mob, EquipmentSlot.FEET, Items.IRON_BOOTS);
				hold(mob, EquipmentSlot.MAINHAND, Items.IRON_AXE);
				hold(mob, EquipmentSlot.OFFHAND, Items.SHIELD);
			}
			case 5 -> {
				wear(mob, EquipmentSlot.HEAD, enchanted(level, Items.DIAMOND_HELMET, Enchantments.PROTECTION, 4));
				wear(mob, EquipmentSlot.CHEST, enchanted(level, Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 4));
				wear(mob, EquipmentSlot.LEGS, enchanted(level, Items.IRON_LEGGINGS, Enchantments.PROTECTION, 4));
				wear(mob, EquipmentSlot.FEET, enchanted(level, Items.IRON_BOOTS, Enchantments.PROTECTION, 4));
				hold(mob, EquipmentSlot.MAINHAND, enchanted(level, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 5, Enchantments.FIRE_ASPECT, 2));
				hold(mob, EquipmentSlot.OFFHAND, enchanted(level, Items.BOW, Enchantments.POWER, 5, Enchantments.PUNCH, 2));
			}
			default -> {
			}
		}
	}

	/** Stand like an armor stand: no walking, no sounds, no despawn, look at the player, no sun fire. */
	private static void freezeForPhoto(Mob mob, ServerPlayer player) {
		// NoAI: does not walk, does not turn, does not attack.
		mob.setNoAi(true);
		// Stays in the world even if you walk far away.
		mob.setPersistenceRequired();
		mob.setSilent(true);
		mob.setCanPickUpLoot(false);
		mob.addTag(TAG);
		// Hidden fire resistance: no sun fire, no potion particles on the screenshot.
		mob.addEffect(new MobEffectInstance(
				MobEffects.FIRE_RESISTANCE,
				MobEffectInstance.INFINITE_DURATION,
				0,
				false,
				false,
				false));
		facePlayer(mob, player);
	}

	/** Body, head, and eyes all look at the player. Without this a summoned mob stares south. */
	private static void facePlayer(Mob mob, ServerPlayer player) {
		Vec3 from = mob.position();
		float yaw = faceYaw(from, player);
		double dx = player.getX() - from.x;
		double dy = player.getEyeY() - mob.getEyeY();
		double dz = player.getZ() - from.z;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		// Negative pitch = looking up toward the player's eyes.
		float pitch = (float) (-(Mth.atan2(dy, horiz) * Mth.RAD_TO_DEG));
		mob.setYRot(yaw);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.setXRot(pitch);
	}

	/** Minecraft yaw: 0 = south. This aims the mob from its feet toward the player. */
	private static float faceYaw(Vec3 from, ServerPlayer player) {
		double dx = player.getX() - from.x;
		double dz = player.getZ() - from.z;
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
	}

	/** The mod spawn already put random armor and weapons on. Clear every slot before the photo kit. */
	private static void clearGear(Mob mob) {
		mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		mob.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		mob.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
		mob.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
	}

	private static void wear(Mob mob, EquipmentSlot slot, Item item) {
		wear(mob, slot, new ItemStack(item));
	}

	/** Drop chance 0: if the photo mob dies, the kit does not scatter on the ground. */
	private static void wear(Mob mob, EquipmentSlot slot, ItemStack stack) {
		mob.setItemSlot(slot, stack);
		mob.setDropChance(slot, 0.0f);
	}

	private static void hold(Mob mob, EquipmentSlot slot, Item item) {
		wear(mob, slot, item);
	}

	private static void hold(Mob mob, EquipmentSlot slot, ItemStack stack) {
		wear(mob, slot, stack);
	}

	/** One enchantment. firstLevel: 4 = Protection IV, 5 = Power V, and so on. */
	private static ItemStack enchanted(ServerLevel level, Item item, ResourceKey<Enchantment> first, int firstLevel) {
		ItemStack stack = new ItemStack(item);
		Holder<Enchantment> holder = level.registryAccess()
				.lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(first);
		EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.set(holder, firstLevel));
		return stack;
	}

	/** Two enchantments on the same item, for example Power IV and Flame I on a bow. */
	private static ItemStack enchanted(
			ServerLevel level,
			Item item,
			ResourceKey<Enchantment> first,
			int firstLevel,
			ResourceKey<Enchantment> second,
			int secondLevel) {
		ItemStack stack = enchanted(level, item, first, firstLevel);
		Holder<Enchantment> holder = level.registryAccess()
				.lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(second);
		EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.set(holder, secondLevel));
		return stack;
	}
}
