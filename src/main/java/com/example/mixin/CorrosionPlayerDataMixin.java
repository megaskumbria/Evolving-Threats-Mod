package com.example.mixin;

import com.example.entity.CorrosionPlayerEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/* Per-player leftovers so armor drain can be a fraction of a durability point each second. */
@Mixin(Player.class)
public class CorrosionPlayerDataMixin implements CorrosionPlayerEntity {

	@Unique
	private final float[] evolvingthreats$corrosionRemainder = new float[13];

	@Unique
	private long evolvingthreats$corrosionNextDrain;

	@Unique
	private long evolvingthreats$corrosionNextSound;

	@Override
	public float evolvingthreats$getCorrosionRemainder(int slotIndex) {
		if (slotIndex < 0 || slotIndex >= evolvingthreats$corrosionRemainder.length) {
			return 0.0f;
		}
		return evolvingthreats$corrosionRemainder[slotIndex];
	}

	@Override
	public void evolvingthreats$setCorrosionRemainder(int slotIndex, float value) {
		if (slotIndex < 0 || slotIndex >= evolvingthreats$corrosionRemainder.length) {
			return;
		}
		evolvingthreats$corrosionRemainder[slotIndex] = value;
	}

	@Override
	public long evolvingthreats$getCorrosionNextDrain() {
		return evolvingthreats$corrosionNextDrain;
	}

	@Override
	public void evolvingthreats$setCorrosionNextDrain(long gameTime) {
		this.evolvingthreats$corrosionNextDrain = gameTime;
	}

	@Override
	public long evolvingthreats$getCorrosionNextSound() {
		return evolvingthreats$corrosionNextSound;
	}

	@Override
	public void evolvingthreats$setCorrosionNextSound(long gameTime) {
		this.evolvingthreats$corrosionNextSound = gameTime;
	}

	@Override
	public void evolvingthreats$clearCorrosionDrain() {
		evolvingthreats$corrosionNextDrain = 0L;
		evolvingthreats$corrosionNextSound = 0L;
		for (int i = 0; i < evolvingthreats$corrosionRemainder.length; i++) {
			evolvingthreats$corrosionRemainder[i] = 0.0f;
		}
	}
}
