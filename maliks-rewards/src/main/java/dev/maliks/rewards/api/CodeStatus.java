package dev.maliks.rewards.api;

/** Outcome of redeeming a code. */
public enum CodeStatus {
	REDEEMED, UNKNOWN, ALREADY_REDEEMED, EXHAUSTED, EXPIRED, NO_PERMISSION
}
