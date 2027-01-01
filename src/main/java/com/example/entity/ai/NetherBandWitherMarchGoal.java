package com.example.entity.ai;

import com.example.entity.NetherBandMember;
import com.example.piglin.NetherBand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * Wither skeletons have no brain, so the piglin walk does not reach them.
 * This goal walks a skeleton-band member to its point, like the illager patrol does.
 * It stands down as soon as the skeleton has a target, so the fight is not interrupted.
 */
public class NetherBandWitherMarchGoal extends Goal {

	/**
	 * Walk speed toward the point, as a fraction of the skeleton's own speed.
	 * 1.2 = the same pace a wither skeleton uses when it attacks (vanilla melee). So the band moves at attack
	 * pace from the moment it appears. 1.0 = a plain walk, which looked passive. Higher = faster march.
	 */
	public static final double WITHER_MARCH_SPEED = 1.2;

	private final Mob mob;

	public NetherBandWitherMarchGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (!(mob instanceof NetherBandMember member) || !member.evolvingthreats$isNetherBand()) {
			return false;
		}
		BlockPos destination = member.evolvingthreats$getBandDestination();
		if (destination == null || mob.getTarget() != null) {
			return false;
		}
		return !arrived(destination);
	}

	@Override
	public boolean canContinueToUse() {
		return canUse();
	}

	@Override
	public void tick() {
		if (!(mob instanceof NetherBandMember member)) {
			return;
		}
		BlockPos destination = member.evolvingthreats$getBandDestination();
		if (destination == null) {
			return;
		}
		if (arrived(destination)) {
			mob.getNavigation().stop();
			return;
		}
		if (mob.getNavigation().isDone()) {
			mob.getNavigation().moveTo(
					destination.getX() + 0.5,
					destination.getY(),
					destination.getZ() + 0.5,
					WITHER_MARCH_SPEED);
		}
	}

	private boolean arrived(BlockPos destination) {
		double radius = NetherBand.ARRIVE_BLOCKS;
		return mob.blockPosition().distSqr(destination) <= radius * radius;
	}
}
