package com.example.client;

import com.example.client.golem.DamagedGolemRenderer;
import com.example.client.piglin.HellBerserkRenderer;
import com.example.client.spawnerhead.SpawnerHeadParticles;
import com.example.client.revive.ReviveClient;
import com.example.client.threat.ThreatHud;
import com.example.client.tool.FloatingToolRenderer;
import com.example.client.silverfish.NetherSilverfishRenderer;
import com.example.client.whiteeyes.WhiteEyesRenderer;
import com.example.golem.DamagedGolem;
import com.example.piglin.HellBerserk;
import com.example.tool.FloatingTool;
import com.example.silverfish.NetherSilverfish;
import com.example.whiteeyes.WhiteEyes;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public class EvolvingThreatsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		SpawnerHeadParticles.register();
		// Threat scale in the upper left corner of the screen.
		ThreatHud.register();
		ReviveClient.register();
		// A picture of a floating instrument. Without this line, the mob is invisible.
		renderer(FloatingTool.TYPE, FloatingToolRenderer::new);
		renderer(DamagedGolem.TYPE, DamagedGolemRenderer::new);
		renderer(WhiteEyes.TYPE, WhiteEyesRenderer::new);
		renderer(HellBerserk.TYPE, HellBerserkRenderer::new);
		renderer(NetherSilverfish.TYPE, NetherSilverfishRenderer::new);
	}

	/** Connects a mob type to the class that draws it. In 26.4 this is a client registry entry. */
	private static <T extends Entity> void renderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
	}
}