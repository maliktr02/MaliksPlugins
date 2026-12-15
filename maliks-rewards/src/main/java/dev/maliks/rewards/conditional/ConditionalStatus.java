package dev.maliks.rewards.conditional;

/**
 * Menu/diagnostic state of a condition-based reward.
 *
 * @param rewardId
 *            reward id
 * @param claimed
 *            already claimed in the current period
 * @param canClaim
 *            permission and conditions match and not yet claimed
 */
public record ConditionalStatus(String rewardId, boolean claimed, boolean canClaim) {

	public boolean locked() {
		return !claimed && !canClaim;
	}
}
