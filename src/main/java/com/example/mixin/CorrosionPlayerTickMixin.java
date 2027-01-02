package com.example.mixin;

import com.example.skeleton.CorrosionArrowSkeleton;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/* Each player tick: if Corrosion is on, armor loses durability once a second. */
@Mixin(Player.class)
public class CorrosionPlayerTickMixin {

	@Inject(method = "tick", at = @At("RETURN"))
	private void evolvingthreats$corrosionTick(CallbackInfo ci) {
		CorrosionArrowSkeleton.tickPlayer((Player) (Object) this);
	}
}
