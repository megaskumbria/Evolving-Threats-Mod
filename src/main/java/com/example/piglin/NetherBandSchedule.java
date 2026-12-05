package com.example.piglin;

/**
 * How a Nether trip pulls the band's appointment earlier.
 * The first trip rolls 14–18 days. Later trips only shorten that appointment, never push it back.
 * No Minecraft types here, so the rule can be checked on its own.
 */
public final class NetherBandSchedule {

	private NetherBandSchedule() {
	}

	/**
	 * @param dueDay world day the band is already due. Negative means there is no appointment yet.
	 * @param today  world day of this trip
	 * @param days   how many days from today the new, shorter wait would be
	 * @return the earlier of the old appointment and today + days
	 */
	public static long shorten(long dueDay, long today, int days) {
		long proposed = today + Math.max(0, days);
		if (dueDay < 0L) {
			return proposed;
		}
		return Math.min(dueDay, proposed);
	}
}
