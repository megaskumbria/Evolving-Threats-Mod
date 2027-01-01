package com.example.mixin;

import com.example.revive.PlayerRevive;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps a downed player lying (low camera and small hitbox) and unable to walk or jump.
 * The game picks the pose anew every tick, on the server and on the player's own client,
 * so both sides need this. The client does not know the server's list and asks clientBodies.
 */
@Mixin(Player.class)
public class PlayerRevivePoseMixin {

	@Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$stayDown(CallbackInfoReturnable<Pose> cir) {
		if (evolvingthreats$isDown()) {
			cir.setReturnValue(Pose.SWIMMING);
		}
	}

	/** "Immobile" is what a sleeping player is: the game throws away walking and jumping. */
	@Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$immobile(CallbackInfoReturnable<Boolean> cir) {
		if (evolvingthreats$isDown()) {
			cir.setReturnValue(true);
		}
	}

	private boolean evolvingthreats$isDown() {
		Player player = (Player) (Object) this;
		return player.level().isClientSide()
				? PlayerRevive.clientBodies.test(player.getId())
				: PlayerRevive.isDowned(player);
	}
}
