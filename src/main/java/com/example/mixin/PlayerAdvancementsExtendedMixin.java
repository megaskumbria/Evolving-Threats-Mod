package com.example.mixin;

import com.example.advancement.ModAdvancements;
import com.example.extended.ExtendedFeatures;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Set;

/**
 * When extended features are off, the cards for floating tools, damaged golems,
 * White Eyes, nether silverfish, explosive arrows, and corrosion arrows
 * are not sent to the client. The saved progress stays.
 * Turning the switch back on shows those cards again.
 */
@Mixin(PlayerAdvancements.class)
public class PlayerAdvancementsExtendedMixin {

	@ModifyVariable(method = "lambda$updateTreeVisibility$1", at = @At("HEAD"), argsOnly = true)
	private boolean evolvingthreats$hideExtendedCards(
			boolean visible,
			Set<?> added,
			Set<?> removed,
			AdvancementNode node
	) {
		if (!visible) {
			return false;
		}
		ServerPlayer player = ((PlayerAdvancementsDirtyAccessor) this).evolvingthreats$getPlayer();
		if (player == null || ExtendedFeatures.enabled(player.level())) {
			return true;
		}
		return !ModAdvancements.hiddenWhenExtendedOff(node.holder().id());
	}
}
