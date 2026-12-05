package com.example.entity;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * One mob in the Nether band: piglin, hell berserk, or hoglin.
 * The mixin on every mob holds the flag. Only band mobs set it.
 * The point is where they are walking (the bed, or where the player stood). It does not follow the player.
 */
public interface NetherBandMember {

	boolean evolvingthreats$isNetherBand();

	void evolvingthreats$setNetherBand(boolean member);

	@Nullable
	BlockPos evolvingthreats$getBandDestination();

	void evolvingthreats$setBandDestination(@Nullable BlockPos pos);

	/** True = the game must not erase this mob for being far away. False = normal despawn rules. */
	void evolvingthreats$setBandPersist(boolean persist);
}
