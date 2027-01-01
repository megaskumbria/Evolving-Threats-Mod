package com.example.client.mixin;

import com.example.client.revive.ReviveClient;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Downed players, and players who are raising someone, send no movement, even if a menu is not covering the keys.
 */
@Mixin(KeyboardInput.class)
public class KeyboardInputReviveMixin {

	@Inject(method = "tick", at = @At("TAIL"))
	private void evolvingthreats$freezeDowned(CallbackInfo ci) {
		if (!ReviveClient.isLocalLocked()) {
			return;
		}
		ClientInput input = (ClientInput) (Object) this;
		input.keyPresses = Input.EMPTY;
		((ClientInputAccessor) input).evolvingthreats$setMoveVector(Vec2.ZERO);
	}
}
