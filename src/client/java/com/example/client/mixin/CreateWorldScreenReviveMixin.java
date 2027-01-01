package com.example.client.mixin;

import com.example.client.revive.ReviveSetupScreen;
import com.example.revive.ReviveWorldSetup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create World first asks whether this world should use revive, and for how many seconds.
 */
@Mixin(CreateWorldScreen.class)
public class CreateWorldScreenReviveMixin {

	@Inject(method = "onCreate", at = @At("HEAD"), cancellable = true)
	private void evolvingthreats$askRevive(CallbackInfo ci) {
		if (ReviveWorldSetup.skipNextPrompt) {
			ReviveWorldSetup.skipNextPrompt = false;
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.gui.setScreen(new ReviveSetupScreen((CreateWorldScreen) (Object) this));
		ci.cancel();
	}
}
