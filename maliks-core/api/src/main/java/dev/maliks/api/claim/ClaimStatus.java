package dev.maliks.api.claim;

/** Outcome of an idempotent claim attempt. */
public enum ClaimStatus {

	/** The claim row was inserted and the reward may be granted. */
	CLAIMED,

	/** The player already claimed this key and period. */
	ALREADY_CLAIMED
}
