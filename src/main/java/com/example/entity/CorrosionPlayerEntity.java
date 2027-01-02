package com.example.entity;

/* Fractional wear, drain timer, and the next hiss/crack while Corrosion is on the player. */
public interface CorrosionPlayerEntity {

	float evolvingthreats$getCorrosionRemainder(int slotIndex);

	void evolvingthreats$setCorrosionRemainder(int slotIndex, float value);

	long evolvingthreats$getCorrosionNextDrain();

	void evolvingthreats$setCorrosionNextDrain(long gameTime);

	long evolvingthreats$getCorrosionNextSound();

	void evolvingthreats$setCorrosionNextSound(long gameTime);

	void evolvingthreats$clearCorrosionDrain();
}
