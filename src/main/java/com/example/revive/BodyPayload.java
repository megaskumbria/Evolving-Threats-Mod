package com.example.revive;

import com.example.EvolvingThreats;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → all clients: entity {@code entityId} is a downed body (lying down) or not anymore.
 * Sent to everyone so that every player sees the body lying on its back, not only the downed one.
 */
public record BodyPayload(int entityId, boolean downed) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<BodyPayload> TYPE =
			new CustomPacketPayload.Type<>(EvolvingThreats.id("revive_body"));

	public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, BodyPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, BodyPayload::entityId,
					ByteBufCodecs.BOOL, BodyPayload::downed,
					BodyPayload::new
			);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
