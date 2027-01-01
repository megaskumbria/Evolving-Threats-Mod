package com.example;

import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Finds a block's own hit, place and step sounds.
 *
 * Why the world is needed: since Minecraft 26.4 block sounds are stored in a registry
 * (BlockSoundSet), and the registry is read from the level (LevelReader).
 *
 * Why Optional: some blocks are silent, so there is no sound. Callers use ifPresent,
 * which plays nothing for those blocks instead of crashing.
 */
public final class BlockSounds {
	private BlockSounds() {}

	/** The sound of hitting the block while breaking it. */
	public static Optional<SoundEvent> hit(LevelReader level, BlockState state) {
		return state.getSounds(level).hitSound().map(Holder::value);
	}

	/** The sound of placing the block. */
	public static Optional<SoundEvent> place(LevelReader level, BlockState state) {
		return state.getSounds(level).placeSound().map(Holder::value);
	}

	/** The sound of stepping on the block. */
	public static Optional<SoundEvent> step(LevelReader level, BlockState state) {
		return state.getSounds(level).stepSound().map(Holder::value);
	}
}
