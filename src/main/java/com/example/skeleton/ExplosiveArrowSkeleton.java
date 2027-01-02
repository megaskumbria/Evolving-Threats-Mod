package com.example.skeleton;

import com.example.entity.ExplosiveSkeletonEntity;
import com.example.mixin.RangedBowAttackGoalAccessor;
import com.example.sight.GlassSight;
import com.example.threat.ThreatScale;
import com.example.threat.ThreatTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Rare skeleton whose arrows explode on hit.
 * Sees the player through glass and ice. If a wall hides the player, it shoots the wall.
 */
public final class ExplosiveArrowSkeleton {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — no new explosive skeletons, the command does not spawn them. */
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
	 * Random health on spawn, both ends included. 30 and 40 = 15 to 20 hearts.
	 * A small explosive skeleton uses this too, not the small 10–16.
	 */
	public static final int HEALTH_MIN = 30;
	public static final int HEALTH_MAX = 40;

	/**
	 * How far it shoots, in blocks. Vanilla skeleton 15. 24 = a bit farther.
	 */
	public static final float ATTACK_RANGE_BLOCKS = 24.0f;

	/** How far it notices the player, in blocks. Must be longer than the bow range. */
	public static final double FOLLOW_RANGE = 32.0;

	/**
	 * Arrow speed. Vanilla skeleton 1.6. 2.0 = reaches 24 blocks instead of dropping short.
	 */
	public static final float ARROW_SPEED = 2.0f;

	/**
	 * Explosion radius. Vanilla TNT is 4. 2 = half as wide, and close-up damage is about half.
	 * Raise it and walls break farther, and the blast hurts more.
	 */
	public static final float EXPLOSION_RADIUS = 2.0f;

	/** How many glass or ice blocks one look may pass. 8 = a thick glass wall. */
	public static final int MAX_TRANSPARENT_BLOCKS = 8;

	/**
	 * How many blocked explosive arrows break a fresh shield.
	 * 5 = the shield is gone on the fifth block. Raise it and the shield lasts longer.
	 * Unbreaking does not stretch this: the author asked for five hits.
	 */
	public static final int SHIELD_HITS_TO_BREAK = 5;

	// ========================================================================

	private static final float VANILLA_ARROW_SPEED = 1.6f;
	private static final float VANILLA_ARC = 0.2f;

	private ExplosiveArrowSkeleton() {
	}

	public static boolean isExplosive(AbstractSkeleton skeleton) {
		return ENABLED
				&& skeleton instanceof ExplosiveSkeletonEntity data
				&& data.evolvingthreats$isExplosive();
	}

	public static boolean canBeExplosive(AbstractSkeleton skeleton) {
		return skeleton instanceof Skeleton || skeleton instanceof Stray || skeleton instanceof Parched;
	}

	/**
	 * Roll spawn chance from day 20. Command spawn sets the mark first: then this keeps it.
	 */
	public static boolean tryRoll(AbstractSkeleton skeleton) {
		if (!ENABLED || !(skeleton instanceof ExplosiveSkeletonEntity data)) {
			return false;
		}
		if (!(skeleton.level() instanceof ServerLevel)) {
			return false;
		}
		if (!canBeExplosive(skeleton)) {
			return false;
		}
		if (data.evolvingthreats$isExplosive()) {
			applyHealth(skeleton);
			return true;
		}
		float chance = ThreatScale.growingChanceFromDay(
				skeleton.level(),
				ThreatTable.EXPLOSIVE_ARROW_DAY,
				SPAWN_CHANCE_START,
				SPAWN_CHANCE);
		if (chance <= 0.0f || skeleton.getRandom().nextFloat() >= chance) {
			return false;
		}
		data.evolvingthreats$setExplosive(true);
		applyHealth(skeleton);
		return true;
	}

	public static void applyHealth(AbstractSkeleton skeleton) {
		if (!isExplosive(skeleton)) {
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

	public static void ensureBow(AbstractSkeleton skeleton) {
		if (!isExplosive(skeleton)) {
			return;
		}
		if (!skeleton.getMainHandItem().is(Items.BOW)) {
			skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		}
		skeleton.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
	}

	/** Plain bow: no Power, Punch, Flame, or Unbreaking. */
	public static void stripBowEnchants(AbstractSkeleton skeleton) {
		if (!isExplosive(skeleton) || skeleton.level().isClientSide()) {
			return;
		}
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND }) {
			ItemStack stack = skeleton.getItemBySlot(slot);
			if (!stack.is(Items.BOW) || !stack.isEnchanted()) {
				continue;
			}
			EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.removeIf(holder -> true));
			skeleton.setItemSlot(slot, stack);
		}
	}

	public static void apply(AbstractSkeleton skeleton, RangedBowAttackGoal<?> bowGoal) {
		if (!isExplosive(skeleton)) {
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

	/**
	 * Line of sight for this skeleton.
	 * Glass and ice never hide the player. A solid wall hides him until the skeleton
	 * already has him as a target: then the bow may still shoot the wall.
	 */
	public static boolean keepOrSeePlayer(AbstractSkeleton skeleton, Entity target) {
		if (!isExplosive(skeleton) || !(target instanceof Player)) {
			return false;
		}
		if (seesThroughTransparent(skeleton, target)) {
			return true;
		}
		return skeleton.getTarget() == target && skeleton.distanceTo(target) <= FOLLOW_RANGE;
	}

	public static boolean seesThroughTransparent(AbstractSkeleton skeleton, Entity target) {
		if (target.level() != skeleton.level()) {
			return false;
		}
		Vec3 to = new Vec3(target.getX(), target.getEyeY(), target.getZ());
		Vec3 from = new Vec3(skeleton.getX(), skeleton.getEyeY(), skeleton.getZ());
		if (from.distanceToSqr(to) > FOLLOW_RANGE * FOLLOW_RANGE) {
			return false;
		}
		Vec3 cursor = from;
		double previousLeft = Double.MAX_VALUE;
		for (int i = 0; i <= MAX_TRANSPARENT_BLOCKS; i++) {
			BlockHitResult hit = skeleton.level().clip(new ClipContext(
					cursor, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, skeleton));
			if (hit.getType() == HitResult.Type.MISS) {
				return true;
			}
			BlockPos pos = hit.getBlockPos();
			BlockState state = skeleton.level().getBlockState(pos);
			if (!isTransparent(state)) {
				return false;
			}
			Vec3 next = pastBlock(pos, hit.getLocation(), to);
			double left = next.distanceToSqr(to);
			if (left >= previousLeft - 1.0e-6) {
				return false;
			}
			previousLeft = left;
			if (left < 1.0e-4) {
				return true;
			}
			cursor = next;
		}
		return false;
	}

	/** Glass and ice. Stone, dirt, leaves, and water still hide the player. */
	public static boolean isTransparent(BlockState state) {
		return GlassSight.isGlass(state) || state.is(BlockTags.ICE);
	}

	public static void trail(AbstractArrow arrow) {
		if (!ENABLED || !(arrow.level() instanceof ServerLevel level) || !fromExplosive(arrow)) {
			return;
		}
		level.sendParticles(ParticleTypes.WHITE_SMOKE, arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0.02, 0.02, 0.02, 0.0);
		level.sendParticles(ParticleTypes.SMOKE, arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0.02, 0.02, 0.02, 0.0);
	}

	/** Arrow hit a block. Explode once, then remove the arrow. */
	public static void onArrowHit(AbstractArrow arrow) {
		onArrowHit(arrow, null);
	}

	/**
	 * Arrow hit a block or a creature. Explode once, then remove the arrow.
	 * A raised shield facing the shot loses one fifth of its bar.
	 */
	public static void onArrowHit(AbstractArrow arrow, Entity hit) {
		if (!ENABLED || !(arrow.level() instanceof ServerLevel level) || !fromExplosive(arrow)) {
			return;
		}
		if (arrow.entityTags().contains("evolvingthreats_exploded")) {
			return;
		}
		arrow.addTag("evolvingthreats_exploded");
		ShieldWear wear = snapshotShield(hit, arrow);
		level.explode(
				arrow,
				arrow.getX(),
				arrow.getY(),
				arrow.getZ(),
				EXPLOSION_RADIUS,
				Level.ExplosionInteraction.TNT);
		applyShieldWear(wear);
		arrow.discard();
	}

	public static void spawn(ServerLevel level, Vec3 pos, LivingEntity lookAt) {
		if (!ENABLED) {
			return;
		}
		AbstractSkeleton skeleton = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
		if (skeleton == null) {
			return;
		}
		float yaw = lookAt == null ? level.getRandom().nextFloat() * 360.0f : faceYaw(pos, lookAt);
		skeleton.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		if (skeleton instanceof ExplosiveSkeletonEntity data) {
			data.evolvingthreats$setExplosive(true);
		}
		skeleton.finalizeSpawn(
				level,
				level.getCurrentDifficultyAt(skeleton.blockPosition()),
				EntitySpawnReason.COMMAND,
				null);
		ensureBow(skeleton);
		stripBowEnchants(skeleton);
		applyHealth(skeleton);
		if (lookAt != null) {
			skeleton.setTarget(lookAt);
		}
		level.addFreshEntity(skeleton);
	}

	private static boolean fromExplosive(AbstractArrow arrow) {
		return arrow.getOwner() instanceof AbstractSkeleton skeleton && isExplosive(skeleton);
	}

	/**
	 * True when this damage is the blast of an explosive skeleton's arrow.
	 * The arrow itself deals no damage: only the explosion hits.
	 */
	public static boolean explosionFrom(DamageSource source) {
		if (!ENABLED || !source.is(DamageTypeTags.IS_EXPLOSION)) {
			return false;
		}
		if (source.getDirectEntity() instanceof AbstractArrow arrow && fromExplosive(arrow)) {
			return true;
		}
		return source.getEntity() instanceof AbstractSkeleton skeleton && isExplosive(skeleton);
	}

	/** Shield facing the arrow, before the blast can change its bar. */
	private static ShieldWear snapshotShield(Entity hit, AbstractArrow arrow) {
		if (!(hit instanceof LivingEntity living) || !living.isBlocking()) {
			return null;
		}
		if (living instanceof Player player && (player.hasInfiniteMaterials() || player.isSpectator())) {
			return null;
		}
		ItemStack shield = living.getItemBlockingWith();
		if (shield == null || shield.isEmpty() || !shield.is(Items.SHIELD) || !shield.isDamageableItem()) {
			return null;
		}
		Vec3 look = living.getViewVector(1.0f);
		Vec3 toArrow = arrow.position().subtract(living.position());
		if (toArrow.lengthSqr() > 1.0e-6 && look.dot(toArrow.normalize()) <= 0.0) {
			return null;
		}
		EquipmentSlot slot = living.getUsedItemHand() == InteractionHand.OFF_HAND
				? EquipmentSlot.OFFHAND
				: EquipmentSlot.MAINHAND;
		return new ShieldWear(living, slot, shield.getDamageValue(), shield.getMaxDamage());
	}

	/** One blocked shot costs one fifth. The blast itself does not add extra wear. */
	private static void applyShieldWear(ShieldWear wear) {
		if (wear == null || wear.max <= 0 || SHIELD_HITS_TO_BREAK <= 0) {
			return;
		}
		ItemStack shield = wear.living.getItemBySlot(wear.slot);
		if (shield.isEmpty() || !shield.is(Items.SHIELD)) {
			shield = wear.living.getItemBlockingWith();
		}
		if (shield == null || shield.isEmpty() || !shield.is(Items.SHIELD) || !shield.isDamageableItem()) {
			return;
		}
		int loss = Math.max(1, (wear.max + SHIELD_HITS_TO_BREAK - 1) / SHIELD_HITS_TO_BREAK);
		int next = wear.before + loss;
		if (next >= wear.max) {
			ItemStack broken = shield.copy();
			wear.living.setItemSlot(wear.slot, ItemStack.EMPTY);
			wear.living.onEquippedItemBroken(broken, wear.slot);
		} else {
			shield.setDamageValue(next);
			wear.living.setItemSlot(wear.slot, shield);
		}
	}

	private record ShieldWear(LivingEntity living, EquipmentSlot slot, int before, int max) {
	}

	private static Vec3 pastBlock(BlockPos pos, Vec3 hit, Vec3 to) {
		double dx = to.x - hit.x;
		double dy = to.y - hit.y;
		double dz = to.z - hit.z;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1.0e-6) {
			return to;
		}
		double tx = dx > 0 ? (pos.getX() + 1.0 - hit.x) / dx : dx < 0 ? (pos.getX() - hit.x) / dx : Double.POSITIVE_INFINITY;
		double ty = dy > 0 ? (pos.getY() + 1.0 - hit.y) / dy : dy < 0 ? (pos.getY() - hit.y) / dy : Double.POSITIVE_INFINITY;
		double tz = dz > 0 ? (pos.getZ() + 1.0 - hit.z) / dz : dz < 0 ? (pos.getZ() - hit.z) / dz : Double.POSITIVE_INFINITY;
		double t = Math.min(tx, Math.min(ty, tz));
		double dist = (t > 0.0 && t != Double.POSITIVE_INFINITY ? t * len : 0.0) + 0.05;
		if (dist >= len) {
			return to;
		}
		double scale = dist / len;
		return new Vec3(hit.x + dx * scale, hit.y + dy * scale, hit.z + dz * scale);
	}

	private static float faceYaw(Vec3 from, LivingEntity lookAt) {
		double dx = lookAt.getX() - from.x;
		double dz = lookAt.getZ() - from.z;
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
	}
}
