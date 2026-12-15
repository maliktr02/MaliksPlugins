package dev.maliks.rewards.config;

/** Extra grant unlocked at a streak length. */
public record StreakTier(int streak, Grant grant) {
}
