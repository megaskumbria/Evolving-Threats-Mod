package com.example.entity;

/* Corrosion archer mark. 0 = not this skeleton. 1–3 = Corrosion I–III. */
public interface CorrosionSkeletonEntity {

	int evolvingthreats$getCorrosionLevel();

	void evolvingthreats$setCorrosionLevel(int level);
}
