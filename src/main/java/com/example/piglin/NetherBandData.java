package com.example.piglin;

import com.example.EvolvingThreats;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * What the world remembers about the Nether band between restarts.
 * Stored in the world folder (data/evolving-threats/nether_band.dat).
 * No balance numbers here — those live in {@link NetherBand}.
 *
 * <p>Days are vanilla world days (the sky), the same counter sieges use. Sleeping moves them.
 */
public final class NetherBandData extends SavedData {

	/** Trips from the overworld into the Nether since the last band appeared. 0 = none this cycle. Capped at 4. */
	public int entries;

	/**
	 * World day the band is due. -1 = no appointment.
	 * The fourth trip does not wait for this day: {@link #immediate} sends them on the return.
	 */
	public long dueDay = -1L;

	/** The wait is over, or the fourth trip happened, and the band has not appeared yet. */
	public boolean owed;

	/** True when the fourth trip is what is owed. They appear on that player's return, day or night. */
	public boolean immediate;

	/** Who last stepped into the Nether. The band uses their bed. Null if nobody this cycle. */
	public @Nullable UUID traveler;

	/**
	 * Which band is owed, rolled once when the wait ends: true = skeletons of the wither, false = piglins.
	 * Kept until the band appears, so a restart does not reroll it.
	 */
	public boolean withers;

	public static final Codec<NetherBandData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("entries", 0).forGetter(data -> data.entries),
			Codec.LONG.optionalFieldOf("due_day", -1L).forGetter(data -> data.dueDay),
			Codec.BOOL.optionalFieldOf("owed", false).forGetter(data -> data.owed),
			Codec.BOOL.optionalFieldOf("immediate", false).forGetter(data -> data.immediate),
			UUIDUtil.STRING_CODEC.optionalFieldOf("traveler").forGetter(data -> Optional.ofNullable(data.traveler)),
			Codec.BOOL.optionalFieldOf("withers", false).forGetter(data -> data.withers)
	).apply(instance, NetherBandData::new));

	public static final SavedDataType<NetherBandData> TYPE = new SavedDataType<>(
			EvolvingThreats.id("nether_band"),
			NetherBandData::new,
			CODEC,
			DataFixTypes.LEVEL
	);

	public NetherBandData() {
	}

	private NetherBandData(int entries, long dueDay, boolean owed, boolean immediate, Optional<UUID> traveler, boolean withers) {
		this.entries = entries;
		this.dueDay = dueDay;
		this.owed = owed;
		this.immediate = immediate;
		this.traveler = traveler.orElse(null);
		this.withers = withers;
	}

	/** One copy per world, kept on the overworld. Any dimension can ask. */
	public static NetherBandData get(ServerLevel anyLevel) {
		return anyLevel.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	/** After the band has actually appeared. The next trip starts a fresh 14–18 day wait. */
	public void resetCycle() {
		this.entries = 0;
		this.dueDay = -1L;
		this.owed = false;
		this.immediate = false;
		this.traveler = null;
		this.withers = false;
		this.setDirty();
	}
}
