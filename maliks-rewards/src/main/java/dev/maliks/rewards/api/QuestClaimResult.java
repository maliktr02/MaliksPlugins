package dev.maliks.rewards.api;

/**
 * Result of claiming a quest reward.
 *
 * @param status
 *            outcome
 * @param questId
 *            quest id that was claimed, or the requested id when unknown
 * @param progress
 *            progress at claim time
 * @param target
 *            target of the quest, {@code 0} when unknown
 */
public record QuestClaimResult(QuestClaimStatus status, String questId, long progress, long target) {
}
