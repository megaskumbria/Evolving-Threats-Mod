package com.example.client.mixin;

import com.example.client.revive.ReviveClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A downed player cannot look around: the mouse does not turn the camera.
 * Menus (Esc) still work, their cursor is not handled here.
 * A helper who is raising someone can still look.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerReviveMixin {

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$noLookWhileDowned(double seconds, CallbackInfo ci) {
		if (ReviveClient.isLocalDowned()) {
			ci.cancel();
		}
	}
}
