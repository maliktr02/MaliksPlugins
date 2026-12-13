package dev.maliks.ac.api;

import java.util.Locale;

/** Checks MaliksAC can flag. */
public enum CheckType {

	/** Horizontal movement faster than the configured limit. */
	SPEED,
	/** Damage dealt from outside the configured reach. */
	REACH,
	/** More attacks than the configured clicks per second. */
	ATTACK_RATE,
	/** Several different targets within a short window. */
	KILLAURA;

	/** Lower-case key used in configuration and messages. */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}
}
