package com.example.extended;

import com.example.EvolvingThreats;
import com.example.advancement.ModAdvancements;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.server.level.ServerLevel;

/**
 * World switch for things that are not in vanilla Minecraft:
 * corrosion, Hell Berserk, nether silverfish, White Eyes, floating tools, damaged golems.
 * Vanilla-mob changes and sieges stay on either way.
 * Old worlds and new worlds start with this on. The Create World screen can turn it off.
 */
public final class ExtendedFeatures {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * Default for a world that never chose. true = corrosion, berserkers, and the other custom mobs can appear.
	 * false = those stay away until a command turns them on.
	 */
	public static final boolean DEFAULT_ON = true;

	// ========================================================================

	public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(DEFAULT_ON)
			.category(GameRuleCategory.MOBS)
			.buildAndRegister(EvolvingThreats.id("extended"));

	/** Choice from the Create World screen. Null = this world was not just created from that screen. */
	public static Boolean pendingEnabled;

	/** Last value already shown on the advancement tab. Null until the first server tick. */
	private static Boolean lastSeen;

	private ExtendedFeatures() {
	}

	/** Loads the game rule before the registries freeze, and applies the Create World choice. */
	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(ExtendedFeatures::applyWorldSetup);
		// The vanilla game-rule screen can flip the switch without the command.
		ServerTickEvents.END_SERVER_TICK.register(ExtendedFeatures::refreshAdvancementsIfChanged);
	}

	public static void remember(boolean enabled) {
		pendingEnabled = enabled;
	}

	public static void applyWorldSetup(MinecraftServer server) {
		if (pendingEnabled == null) {
			return;
		}
		server.getGameRules().set(RULE, pendingEnabled, server);
		pendingEnabled = null;
	}

	public static boolean enabled(Level level) {
		if (!(level instanceof ServerLevel server)) {
			return DEFAULT_ON;
		}
		return enabled(server.getServer());
	}

	public static boolean enabled(MinecraftServer server) {
		return Boolean.TRUE.equals(server.getGameRules().get(RULE));
	}

	public static void setEnabled(MinecraftServer server, boolean enabled) {
		server.getGameRules().set(RULE, enabled, server);
		lastSeen = enabled;
		ModAdvancements.refreshVisibility(server);
	}

	private static void refreshAdvancementsIfChanged(MinecraftServer server) {
		boolean on = enabled(server);
		if (lastSeen != null && lastSeen == on) {
			return;
		}
		boolean changed = lastSeen != null;
		lastSeen = on;
		if (changed) {
			ModAdvancements.refreshVisibility(server);
		}
	}
}
