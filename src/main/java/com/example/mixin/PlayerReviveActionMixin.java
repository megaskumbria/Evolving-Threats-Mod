package com.example.mixin;

import com.example.revive.PlayerRevive;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A downed player cannot attack, drop items, or be treated as a mob target.
 */
@Mixin(Player.class)
public class PlayerReviveActionMixin {

	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$noAttackWhileDowned(Entity target, CallbackInfo ci) {
		if (PlayerRevive.isDowned((Player) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "canDropItems", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$keepItemsWhileDowned(CallbackInfoReturnable<Boolean> cir) {
		if (PlayerRevive.isDowned((Player) (Object) this)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$mobsIgnoreDowned(CallbackInfoReturnable<Boolean> cir) {
		if (PlayerRevive.isDowned((Player) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
