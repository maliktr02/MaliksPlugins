package dev.maliks.rewards.api;

/**
 * Progress of one quest for a player in the current period.
 *
 * @param id
 *            quest id
 * @param objective
 *            objective counter key
 * @param progress
 *            current progress
 * @param target
 *            progress required to complete the quest
 * @param periodKey
 *            current period key
 * @param claimed
 *            whether the reward was already claimed in this period
 */
public record QuestStatus(String id, String objective, long progress, long target, String periodKey, boolean claimed) {

	public boolean completed() {
		return progress >= target;
	}

	/** Completed and not yet claimed; permission is checked separately. */
	public boolean canClaim() {
		return completed() && !claimed;
	}
}
