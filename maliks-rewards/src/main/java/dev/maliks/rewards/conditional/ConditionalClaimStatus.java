package dev.maliks.rewards.conditional;

/** Outcome of claiming a condition-based reward. */
public enum ConditionalClaimStatus {
	CLAIMED, ALREADY_CLAIMED, UNKNOWN, NO_PERMISSION, LOCKED
}
