package com.example.enderman;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rare scare: a nearby enderman, even a calm one, blinks next to the player
 * and blinds them for a few seconds. He does not become angry from this jump.
 */
public final class EndermanScare {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — no scare jumps and no blindness from this trick. */
	public static final boolean ENABLED = true;

	/**
	 * How often each enderman tries, in ticks. 20 ticks = 1 second. 600 = every 30 seconds.
	 * Lower = more tries. Each enderman rolls on his own beat.
	 */
	public static final int ROLL_EVERY_TICKS = 30 * 20;

	/**
	 * Chance (0.0–1.0) on each try. 0.02 = 2%, about one in fifty.
	 * 0 = never. FIXED from day 0: days and the moon do not change it.
	 */
	public static final float SCARE_CHANCE = 0.02f;

	/**
	 * How far the player may be, in blocks. 64 = vanilla enderman sight.
	 * Raise it and a farther enderman can still jump in.
	 */
	public static final double RANGE_BLOCKS = 64.0;

	/** Closest landing, blocks from the player. 1 = right beside. */
	public static final double LAND_MIN_BLOCKS = 1.0;

	/** Farthest landing, blocks from the player. 2 = still in arm's reach. */
	public static final double LAND_MAX_BLOCKS = 2.0;

	/** How many spots to try around the player. 8 = one try per side. */
	public static final int LAND_TRIES = 8;

	/** Blindness length, seconds. 5 = five seconds of a dark screen. Milk still clears it. */
	public static final int BLINDNESS_SECONDS = 5;

	// ========================================================================

	private EndermanScare() {
	}

	/** Every enderman server AI step. Most steps do nothing. The End is skipped: too many endermen there. */
	public static void tick(Enderman enderman, ServerLevel level) {
		if (!ENABLED || !enderman.isAlive() || ROLL_EVERY_TICKS <= 0 || SCARE_CHANCE <= 0.0f) {
			return;
		}
		if (level.dimension() == Level.END) {
			return;
		}
		long salt = enderman.getUUID().getLeastSignificantBits() & Long.MAX_VALUE;
		if (Math.floorMod(level.getGameTime() + salt, ROLL_EVERY_TICKS) != 0) {
			return;
		}
		ServerPlayer player = nearestPlayer(enderman, level);
		if (player == null) {
			return;
		}
		if (enderman.getRandom().nextFloat() >= SCARE_CHANCE) {
			return;
		}
		if (!landBeside(enderman, player, level)) {
			return;
		}
		player.addEffect(new MobEffectInstance(
				MobEffects.BLINDNESS,
				Math.max(1, BLINDNESS_SECONDS) * 20,
				0,
				false,
				true,
				true), enderman);
	}

	private static ServerPlayer nearestPlayer(Enderman enderman, ServerLevel level) {
		ServerPlayer best = null;
		double bestDist = RANGE_BLOCKS * RANGE_BLOCKS;
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			double dist = enderman.distanceToSqr(player);
			if (dist <= bestDist) {
				bestDist = dist;
				best = player;
			}
		}
		return best;
	}

	/** Jump to a free spot 1–2 blocks from the player. No spot: no scare. */
	private static boolean landBeside(Enderman enderman, Player player, ServerLevel level) {
		var random = enderman.getRandom();
		double min = Math.min(LAND_MIN_BLOCKS, LAND_MAX_BLOCKS);
		double max = Math.max(LAND_MIN_BLOCKS, LAND_MAX_BLOCKS);
		for (int attempt = 0; attempt < LAND_TRIES; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = min + random.nextDouble() * Math.max(0.0, max - min);
			double x = player.getX() + Math.cos(angle) * distance;
			double z = player.getZ() + Math.sin(angle) * distance;
			double y = player.getY();
			if (!canStand(level, enderman, x, y, z)) {
				continue;
			}
			return enderman.teleport(x, y, z);
		}
		return false;
	}

	/** Air for his height, solid ground, no water or lava. */
	private static boolean canStand(ServerLevel level, Enderman enderman, double x, double y, double z) {
		BlockPos feet = BlockPos.containing(x, y, z);
		if (!level.isLoaded(feet) || !level.getWorldBorder().isWithinBounds(feet)) {
			return false;
		}
		AABB box = enderman.getDimensions(enderman.getPose()).makeBoundingBox(new Vec3(x, y, z));
		if (!level.noBlockCollision(enderman, box) || level.containsAnyLiquid(box)) {
			return false;
		}
		BlockPos below = BlockPos.containing(x, y - 0.05, z);
		BlockState ground = level.getBlockState(below);
		if (ground.getFluidState().is(FluidTags.WATER) || ground.getFluidState().is(FluidTags.LAVA)) {
			return false;
		}
		return !ground.getCollisionShape(level, below).isEmpty();
	}
}
