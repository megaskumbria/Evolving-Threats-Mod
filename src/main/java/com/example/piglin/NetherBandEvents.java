package com.example.piglin;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Wires the Nether band into the game: one tick in the overworld, and a trip into the Nether.
 */
public final class NetherBandEvents {

	private NetherBandEvents() {
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(NetherBand::tick);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(NetherBandEvents::onLevelChange);
	}

	private static void onLevelChange(ServerPlayer player, Level origin, Level destination) {
		if (origin.dimension() == Level.OVERWORLD && destination.dimension() == Level.NETHER) {
			NetherBand.onEnterNether(player);
		}
	}
}
