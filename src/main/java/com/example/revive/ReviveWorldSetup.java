package com.example.revive;

/**
 * Choice from the "Create world" question. The client writes it, then the new world reads it once.
 * Dedicated servers never see this screen: the mode stays off until a command turns it on.
 */
public final class ReviveWorldSetup {

	/** null — this world was not just created from the question screen. */
	public static Boolean pendingEnabled;

	/** Seconds chosen on that screen. Ignored when pendingEnabled is null. */
	public static int pendingSeconds = PlayerRevive.DEFAULT_SECONDS;

	/** Client: skip the Create World question once, after the player already answered. */
	public static boolean skipNextPrompt;

	private ReviveWorldSetup() {
	}

	public static void remember(boolean enabled, int seconds) {
		pendingEnabled = enabled;
		pendingSeconds = PlayerRevive.clampSeconds(seconds);
	}

	public static void clear() {
		pendingEnabled = null;
		pendingSeconds = PlayerRevive.DEFAULT_SECONDS;
		skipNextPrompt = false;
	}
}
