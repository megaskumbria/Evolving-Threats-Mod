package com.example.mixin;

import com.example.entity.ExplosiveSkeletonEntity;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/* Explosive-arrow mark lives on every abstract skeleton, including stray, parched and small. */
@Mixin(AbstractSkeleton.class)
public class ExplosiveSkeletonDataMixin implements ExplosiveSkeletonEntity {

	@Unique
	private boolean evolvingthreats$explosive;

	@Override
	public boolean evolvingthreats$isExplosive() {
		return evolvingthreats$explosive;
	}

	@Override
	public void evolvingthreats$setExplosive(boolean explosive) {
		this.evolvingthreats$explosive = explosive;
	}
}
