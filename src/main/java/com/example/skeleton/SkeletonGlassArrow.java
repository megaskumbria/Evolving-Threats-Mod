package com.example.skeleton;

import com.example.sight.GlassSight;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Skeleton arrows break glass and glass panes when they hit them.
 * The arrow is not removed by this code: the game already stopped it in the block,
 * and once the glass is gone the arrow falls down, the same as when its block is removed.
 * Glass check is {@link GlassSight#isGlass}, so stained and tinted glass count too.
 */
public final class SkeletonGlassArrow {

	// ===================== SETTINGS (change these numbers) =====================

	/** Turn on the mechanics. False - skeleton arrows do not break glass. */
	public static final boolean ENABLED = true;

	// ========================================================================

	private SkeletonGlassArrow() {
	}

	/**
	 Arrow hit a block. Called after the game has already stopped the arrow.
	 Only arrows shot by a skeleton count. Other blocks are not touched.
	 The glass is destroyed with drops (glass shards), like a player breaking it.
	 */
	public static void onBlockHit(AbstractArrow arrow, BlockHitResult hit) {
		if (!ENABLED || !(arrow.level() instanceof ServerLevel level)) {
			return;
		}
		if (!(arrow.getOwner() instanceof AbstractSkeleton)) {
			return;
		}
		BlockPos pos = hit.getBlockPos();
		if (!GlassSight.isGlass(level.getBlockState(pos))) {
			return;
		}
		level.destroyBlock(pos, true);
	}
}
