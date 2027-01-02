package com.example.skeleton;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * HUD effect for armor oxidation. The drain itself lives in {@link CorrosionArrowSkeleton}.
 * Milk does not list this effect as a cure: see the milk mixin.
 */
public final class CorrosionEffect extends MobEffect {

	public CorrosionEffect() {
		super(MobEffectCategory.HARMFUL, 0x3CB043);
	}

	@Override
	public String getDescriptionId() {
		return "effect.evolving-threats.corrosion";
	}
}
