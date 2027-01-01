package com.example.entity.ai;

import com.example.BlockSounds;

import com.example.illager.VindicatorWoodBreak;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 The champion cuts a wooden block if there is no way to the goal because of it.
 Stone and earth do not touch. If he can already see and hit the target, he does not start cutting.
 A target hidden by wood is kept: see {@link com.example.illager.VindicatorWoodBreak#keepTargetThroughWood}.
 As long as he cuts, the axe remains in his hand. As soon as the path is open or the goal is near,
 * The chopping lets it go and the usual axe kick works again.
 */
public class VindicatorChopGoal extends Goal {

	private final Vindicator vindicator;

	private long nextCheckGameTime;
	private long nextPathCheckGameTime;
	private long lastStopGameTime;

	/** True, while we still need this cabin. False - to make a move to the usual blow. */
	private boolean chopping;

	private BlockPos breakPos;
	private float progress;
	private int ticksSinceSwing;

	public VindicatorChopGoal(Vindicator vindicator) {
		this.vindicator = vindicator;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!VindicatorWoodBreak.canChop(vindicator) || vindicator.isPassenger()) {
			return false;
		}
		// The game drops a target it cannot see. Put it back before deciding to chop.
		VindicatorWoodBreak.keepTargetThroughWood(vindicator);
		long now = vindicator.level().getGameTime();
		if (now < nextCheckGameTime) {
			return false;
		}
		nextCheckGameTime = now + VindicatorWoodBreak.CHECK_INTERVAL_TICKS;
		return isBlockedByWood();
	}

	@Override
	public boolean canContinueToUse() {
		if (!chopping || !VindicatorWoodBreak.canChop(vindicator)) {
			return false;
		}
		VindicatorWoodBreak.keepTargetThroughWood(vindicator);
		LivingEntity target = vindicator.getTarget();
		if (target == null || !target.isAlive()) {
			return false;
		}
		if (vindicator.distanceTo(target) > VindicatorWoodBreak.MAX_DISTANCE_TO_TARGET) {
			return false;
		}
		// Close enough and the axe can actually reach the target: stop chopping and hit.
		// A closed door also counts as "close", but the hit would land on the door, so keep chopping.
		return !canHitDirectly(target);
	}

	@Override
	public void start() {
		chopping = true;
		ticksSinceSwing = 0;
		// Crossed arms hide the axe. While he's chopping, he stays in the battle stand, the axe is visible.
		vindicator.setAggressive(true);
		long now = vindicator.level().getGameTime();
		nextPathCheckGameTime = now + VindicatorWoodBreak.CHECK_INTERVAL_TICKS;
		if (breakPos != null && now - lastStopGameTime > VindicatorWoodBreak.KEEP_PROGRESS_TICKS) {
			clearCracks();
			breakPos = null;
			progress = 0.0f;
		}
	}

	@Override
	public void tick() {
		VindicatorWoodBreak.keepTargetThroughWood(vindicator);
		LivingEntity target = vindicator.getTarget();
		if (target == null) {
			return;
		}
		Level level = vindicator.level();
		long now = level.getGameTime();
		if (vindicator.distanceTo(target) > VindicatorWoodBreak.MAX_DISTANCE_TO_TARGET
				|| canHitDirectly(target)) {
			finish();
			return;
		}
		if (now >= nextPathCheckGameTime) {
			nextPathCheckGameTime = now + VindicatorWoodBreak.CHECK_INTERVAL_TICKS;
			if (hasReachablePath(target)) {
				finish();
				vindicator.getNavigation().moveTo(target, 1.0);
				return;
			}
		}
		if (breakPos != null) {
			BlockState state = level.getBlockState(breakPos);
			if (!isChopTarget(level, breakPos, state)) {
				clearCracks();
				breakPos = null;
				progress = 0.0f;
			}
		}
		if (breakPos == null) {
			breakPos = pickWood(target);
			progress = 0.0f;
			if (breakPos == null) {
				finish();
				vindicator.getNavigation().moveTo(target, 1.0);
				return;
			}
		}
		chop(level);
	}

	@Override
	public void stop() {
		chopping = false;
		lastStopGameTime = vindicator.level().getGameTime();
		// A crack on the block is not erased immediately: if it is distracted, progress still lives a few seconds.
		// The goal is still there - a conventional strike will lift the axe itself. No target - arms crossed again.
		if (vindicator.getTarget() == null) {
			vindicator.setAggressive(false);
		}
	}

	private void finish() {
		chopping = false;
		clearCracks();
		breakPos = null;
		progress = 0.0f;
	}

	private void chop(Level level) {
		BlockState state = level.getBlockState(breakPos);
		vindicator.setAggressive(true);
		vindicator.getLookControl().setLookAt(Vec3.atCenterOf(breakPos));
		vindicator.getNavigation().stop();
		progress += VindicatorWoodBreak.progressPerTick(vindicator, level, breakPos, state);
		ticksSinceSwing++;
		if (ticksSinceSwing >= 6) {
			ticksSinceSwing = 0;
			vindicator.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			BlockSounds.hit(level, state).ifPresent(sound -> level.playSound(null, breakPos, sound, SoundSource.HOSTILE, 0.6f, 0.8f));
		}
		if (progress >= 1.0f) {
			level.destroyBlock(breakPos, VindicatorWoodBreak.DROP_ITEMS, vindicator);
			clearCracks();
			breakPos = null;
			progress = 0.0f;
		} else {
			level.destroyBlockProgress(vindicator.getId(), breakPos, Math.min(9, (int) (progress * 10.0f)));
		}
	}

	private void clearCracks() {
		if (breakPos != null) {
			vindicator.level().destroyBlockProgress(vindicator.getId(), breakPos, -1);
		}
	}

	private boolean isBlockedByWood() {
		LivingEntity target = vindicator.getTarget();
		if (target == null || !target.isAlive()) {
			return false;
		}
		if (vindicator.distanceTo(target) > VindicatorWoodBreak.MAX_DISTANCE_TO_TARGET) {
			return false;
		}
		if (canHitDirectly(target)) {
			return false;
		}
		if (hasReachablePath(target)) {
			return false;
		}
		return pickWood(target) != null;
	}

	/** True when the axe can strike the target, not the wooden wall in front of it. */
	private boolean canHitDirectly(LivingEntity target) {
		return vindicator.isWithinMeleeAttackRange(target) && vindicator.getSensing().hasLineOfSight(target);
	}

	private boolean hasReachablePath(LivingEntity target) {
		Path path = vindicator.getNavigation().createPath(target, 0);
		return path != null && path.canReach();
	}

	private BlockPos pickWood(LivingEntity target) {
		Level level = vindicator.level();
		BlockPos feet = vindicator.blockPosition();
		Direction primary = horizontalDirectionTo(target);
		Direction secondary = secondaryDirection(target, primary);
		for (Direction direction : new Direction[] { primary, secondary }) {
			BlockPos front = feet.relative(direction);
			for (int y = feet.getY(); y <= feet.getY() + 1; y++) {
				BlockPos candidate = new BlockPos(front.getX(), y, front.getZ());
				if (!isChopTarget(level, candidate, level.getBlockState(candidate))) {
					continue;
				}
				if (vindicator.distanceToSqr(Vec3.atCenterOf(candidate)) > reachSqr()) {
					continue;
				}
				return candidate;
			}
		}
		return null;
	}

	private boolean isChopTarget(Level level, BlockPos pos, BlockState state) {
		return VindicatorWoodBreak.isWoodenObstacle(level, pos, state);
	}

	private Direction horizontalDirectionTo(LivingEntity target) {
		double dx = target.getX() - vindicator.getX();
		double dz = target.getZ() - vindicator.getZ();
		if (Math.abs(dx) >= Math.abs(dz)) {
			return dx >= 0.0 ? Direction.EAST : Direction.WEST;
		}
		return dz >= 0.0 ? Direction.SOUTH : Direction.NORTH;
	}

	private Direction secondaryDirection(LivingEntity target, Direction primary) {
		if (primary.getAxis() == Direction.Axis.X) {
			return target.getZ() >= vindicator.getZ() ? Direction.SOUTH : Direction.NORTH;
		}
		return target.getX() >= vindicator.getX() ? Direction.EAST : Direction.WEST;
	}

	private static double reachSqr() {
		double reach = VindicatorWoodBreak.REACH;
		return reach * reach;
	}
}
