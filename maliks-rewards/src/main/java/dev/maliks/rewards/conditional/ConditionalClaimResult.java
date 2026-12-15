package dev.maliks.rewards.conditional;

/** Result of claiming a condition-based reward. */
public record ConditionalClaimResult(ConditionalClaimStatus status, String rewardId) {
}
