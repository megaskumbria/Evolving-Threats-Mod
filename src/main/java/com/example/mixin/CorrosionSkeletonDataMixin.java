package com.example.mixin;

import com.example.entity.CorrosionSkeletonEntity;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/* Corrosion level lives on every abstract skeleton, including stray, parched and small. */
@Mixin(AbstractSkeleton.class)
public class CorrosionSkeletonDataMixin implements CorrosionSkeletonEntity {

	@Unique
	private int evolvingthreats$corrosionLevel;

	@Override
	public int evolvingthreats$getCorrosionLevel() {
		return evolvingthreats$corrosionLevel;
	}

	@Override
	public void evolvingthreats$setCorrosionLevel(int level) {
		this.evolvingthreats$corrosionLevel = Math.max(0, level);
	}
}
