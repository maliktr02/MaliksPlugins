package dev.maliks.kits.api;

/** Outcome of a kit claim attempt. */
public enum KitClaimStatus {

	/** The kit was granted. */
	CLAIMED,

	/** The kit is still on cooldown. */
	ON_COOLDOWN,

	/** The player already claimed this one-time kit. */
	ALREADY_CLAIMED,

	/** No kit with that identifier exists. */
	UNKNOWN,

	/** The player lacks maliks.kits.use or the kit's own permission. */
	NO_PERMISSION
}
