package dev.maliks.rewards.period;

/** How often a claim can be repeated. */
public enum PeriodType {

	/** Claimable a single time ever. */
	ONCE, DAILY, WEEKLY, MONTHLY;

	public static PeriodType parse(String raw, PeriodType fallback) {
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
			case "once" -> ONCE;
			case "daily" -> DAILY;
			case "weekly" -> WEEKLY;
			case "monthly" -> MONTHLY;
			default -> fallback;
		};
	}
}
