package com.example.revive;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * TEST ONLY: a fake "downed body" made of an armor stand, so one player can try revive alone.
 * Command: /evolvingthreats revive test (needs gamemaster permission).
 * It only spawns the stand. Clicks, progress bar, timer and the helper lock are the real ones
 * from PlayerRevive.
 */
public final class ReviveTestDummy {

	// Distance in blocks in front of the player where the body appears.
	private static final double SPAWN_DISTANCE = 2.0;
	// Stand pose in degrees for the torso. 90 makes the upper body fall forward, an approximation of lying.
	private static final float BODY_TILT_DEGREES = 90.0f;

	private ReviveTestDummy() {
	}

	/** Command entry point: spawn one test body in front of the player. */
	public static int spawn(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(Component.literal("Only a player can spawn the test body."));
			return 0;
		}
		ServerLevel level = (ServerLevel) player.level();
		Vec3 look = player.getLookAngle();
		double x = player.getX() + look.x * SPAWN_DISTANCE;
		double z = player.getZ() + look.z * SPAWN_DISTANCE;

		ArmorStand stand = new ArmorStand(level, x, player.getY(), z);
		stand.setCustomName(Component.literal("Test body"));
		stand.setCustomNameVisible(true);
		stand.setBodyPose(new Rotations(BODY_TILT_DEGREES, 0.0f, 0.0f));
		level.addFreshEntity(stand);

		int seconds = PlayerRevive.seconds(level.getServer());
		PlayerRevive.addTestBody(stand, seconds * 20);
		player.sendSystemMessage(Component.literal("Test body spawned. Time: " + seconds + " s."));
		return 1;
	}
}
