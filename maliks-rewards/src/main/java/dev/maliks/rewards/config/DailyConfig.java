package dev.maliks.rewards.config;

import java.util.List;

/**
 * Daily login reward settings.
 *
 * @param enabled
 *            whether daily rewards can be claimed
 * @param resetHour
 *            hour of day (0-23) when the daily period changes
 * @param permission
 *            optional permission node, empty for everyone
 * @param base
 *            base grant on every claim
 * @param tiers
 *            extra grants for streaks, sorted by streak length
 */
public record DailyConfig(boolean enabled, int resetHour, String permission, Grant base, List<StreakTier> tiers) {

	public DailyConfig {
		permission = permission == null ? "" : permission.trim();
		tiers = List.copyOf(tiers == null ? List.of() : tiers);
	}

	/** Sums the base grant and every tier reached at {@code streak}. */
	public Grant grantFor(int streak) {
		Grant total = base;
		for (StreakTier tier : tiers) {
			if (streak >= tier.streak()) {
				total = total.plus(tier.grant());
			}
		}
		return total;
	}
}
