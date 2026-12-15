package dev.maliks.rewards.api;

/** Outcome of {@link RewardsService#claimDaily(java.util.UUID)}. */
public enum DailyClaimStatus {
	CLAIMED, ALREADY_CLAIMED, DISABLED, NO_PERMISSION
}
