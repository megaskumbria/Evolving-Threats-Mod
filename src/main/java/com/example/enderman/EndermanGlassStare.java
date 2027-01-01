package com.example.enderman;

import com.example.advancement.ModAdvancements;
import com.example.mixin.EndermanStaredByInvoker;
import com.example.sight.GlassSight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;

/**
 * Looking an enderman in the eyes through glass angers him, the same as looking in the open.
 * Vanilla stare stops on glass. A carved pumpkin still hides the player.
 * Iron bars, ice, leaves, and a stone wall still block the stare.
 * FIXED: from day 0, always on, moon ignored.
 */
public final class EndermanGlassStare {

	// ===================== SETTINGS (change these numbers) =====================

	/**
	 * false — glass hides the player from the stare again, as in a normal game.
	 * true — a stare through glass, stained glass, tinted glass, or their panes angers him.
	 */
	public static final boolean ENABLED = true;

	// ========================================================================

	private EndermanGlassStare() {
	}

	/**
	 * Called from the vanilla stare check, after the pumpkin check already passed.
	 * First the usual stare. If that fails, the same look is tried as if transparent blocks were air,
	 * then {@link GlassSight#sees} keeps only glass — not iron bars.
	 */
	public static boolean stared(
			Enderman enderman,
			Player player,
			double cone,
			boolean adjustForDistance,
			boolean seeThroughTransparentBlocks,
			double[] gazeHeights) {
		boolean vanilla = enderman.isLookingAtMe(
				player, cone, adjustForDistance, seeThroughTransparentBlocks, gazeHeights);
		if (vanilla || !ENABLED) {
			return vanilla;
		}
		if (!enderman.isLookingAtMe(player, cone, adjustForDistance, true, gazeHeights)) {
			return false;
		}
		if (!GlassSight.sees(enderman, player)) {
			return false;
		}
		// Vanilla already failed: glass is what let the stare through. Open air does not count.
		if (player instanceof ServerPlayer serverPlayer) {
			ModAdvancements.onGlassStare(serverPlayer);
		}
		return true;
	}

	/**
	 * The enderman found nobody in the usual way. Look again for a player who stares at him through glass.
	 * The usual search also asks whether the enderman himself sees the player, and glass blocks that,
	 * so passing the stare check alone never made him angry.
	 * This second search skips his own sight test and asks for the stare and a glass-or-air view instead,
	 * so a stone wall still hides the player.
	 */
	public static Player findStarerThroughGlass(ServerLevel level, Enderman enderman) {
		if (!ENABLED) {
			return null;
		}
		TargetingConditions conditions = TargetingConditions.forCombat()
				.ignoreLineOfSight()
				.range(enderman.getAttributeValue(Attributes.FOLLOW_RANGE))
				.selector((target, serverLevel) -> target instanceof Player player
						&& GlassSight.sees(enderman, player)
						&& ((EndermanStaredByInvoker) enderman).evolvingthreats$isBeingStaredBy(player)
						&& !enderman.hasIndirectPassenger(player));
		return level.getNearestPlayer(conditions, enderman);
	}

	/** Mixin entry: the stare target is always a player in vanilla, this keeps the types honest. */
	public static boolean stared(
			Enderman enderman,
			LivingEntity target,
			double cone,
			boolean adjustForDistance,
			boolean seeThroughTransparentBlocks,
			double[] gazeHeights) {
		if (!(target instanceof Player player)) {
			return enderman.isLookingAtMe(
					target, cone, adjustForDistance, seeThroughTransparentBlocks, gazeHeights);
		}
		return stared(enderman, player, cone, adjustForDistance, seeThroughTransparentBlocks, gazeHeights);
	}
}
