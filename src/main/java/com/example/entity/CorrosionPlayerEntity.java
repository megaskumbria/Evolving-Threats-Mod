package com.example.entity;

/* Fractional armor wear and the next drain tick while Corrosion is on the player. */
public interface CorrosionPlayerEntity {

	float evolvingthreats$getCorrosionRemainder(int slotIndex);

	void evolvingthreats$setCorrosionRemainder(int slotIndex, float value);

	long evolvingthreats$getCorrosionNextDrain();

	void evolvingthreats$setCorrosionNextDrain(long gameTime);

	void evolvingthreats$clearCorrosionDrain();
}
