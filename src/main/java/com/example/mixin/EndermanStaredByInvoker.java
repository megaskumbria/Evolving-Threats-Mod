package com.example.mixin;

import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the glass rule ask the vanilla private question "is this player staring at me?". */
@Mixin(Enderman.class)
public interface EndermanStaredByInvoker {

	@Invoker("isBeingStaredBy")
	boolean evolvingthreats$isBeingStaredBy(Player player);
}
