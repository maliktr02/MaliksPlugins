package dev.maliks.rewards.api;

/**
 * Snapshot of a player's daily reward state.
 *
 * @param streak
 *            current login streak in days, {@code 0} when never claimed
 * @param claimedToday
 *            whether the current period was already claimed
 * @param periodKey
 *            current daily period key, e.g. {@code 2026-12-15}
 */
public record DailyStatus(int streak, boolean claimedToday, String periodKey) {
}
