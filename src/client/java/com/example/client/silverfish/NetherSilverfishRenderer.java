package com.example.client.silverfish;

import com.example.EvolvingThreats;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SilverfishRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Same silverfish model, dark red texture. Size comes from the SCALE attribute. */
public class NetherSilverfishRenderer extends SilverfishRenderer {

	private static final Identifier TEXTURE = EvolvingThreats.id("textures/entity/nether_silverfish.png");

	public NetherSilverfishRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}
}
