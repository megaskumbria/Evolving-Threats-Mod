package com.example.mixin;

import com.example.enderman.EndermanScare;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enderman server AI step. The scare roll lives here.
 * The jump and blindness are in {@link EndermanScare}.
 */
@Mixin(Enderman.class)
public class EndermanScareMixin {

	@Inject(method = "customServerAiStep", at = @At("RETURN"))
	private void evolvingthreats$scare(ServerLevel level, CallbackInfo ci) {
		EndermanScare.tick((Enderman) (Object) this, level);
	}
}
