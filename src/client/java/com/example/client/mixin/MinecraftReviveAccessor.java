package com.example.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets revive stop a held right button from clicking again and again by itself. */
@Mixin(Minecraft.class)
public interface MinecraftReviveAccessor {

	@Accessor("rightClickDelay")
	void evolvingthreats$setRightClickDelay(int ticks);
}
