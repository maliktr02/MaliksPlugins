package dev.maliks.rewards.api;

/**
 * Result of a daily reward claim.
 *
 * @param status
 *            outcome
 * @param streak
 *            streak after the claim (or the current streak when already
 *            claimed)
 */
public record DailyClaimResult(DailyClaimStatus status, int streak) {
}
