package com.example.revive;

import com.example.EvolvingThreats;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client: whether this client is downed, the timer, and revive-click progress.
 * remainingTicks is frozen while paused is true. totalTicks is the full timer, for the time bar.
 * reviving is true for the helper; nextIsLeft is the mouse button the helper must press next.
 */
public record RevivePayload(
		boolean downed,
		int remainingTicks,
		int totalTicks,
		boolean paused,
		int clicks,
		int clicksNeeded,
		boolean reviving,
		boolean nextIsLeft
) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<RevivePayload> TYPE =
			new CustomPacketPayload.Type<>(EvolvingThreats.id("revive_state"));

	public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, RevivePayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.BOOL, RevivePayload::downed,
					ByteBufCodecs.VAR_INT, RevivePayload::remainingTicks,
					ByteBufCodecs.VAR_INT, RevivePayload::totalTicks,
					ByteBufCodecs.BOOL, RevivePayload::paused,
					ByteBufCodecs.VAR_INT, RevivePayload::clicks,
					ByteBufCodecs.VAR_INT, RevivePayload::clicksNeeded,
					ByteBufCodecs.BOOL, RevivePayload::reviving,
					ByteBufCodecs.BOOL, RevivePayload::nextIsLeft,
					RevivePayload::new
			);

	public static RevivePayload cleared() {
		return new RevivePayload(false, 0, 0, false, 0, PlayerRevive.CLICKS_NEEDED, false, false);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
