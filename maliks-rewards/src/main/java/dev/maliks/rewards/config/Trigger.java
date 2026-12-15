package dev.maliks.rewards.config;

/** When a condition-based reward is attempted. */
public enum Trigger {

	/** Granted automatically on join when every condition matches. */
	JOIN,

	/** Claimed manually with {@code /rewards claim <id>} or the menu. */
	MANUAL;

	public static Trigger parse(String raw, Trigger fallback) {
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
			case "join" -> JOIN;
			case "manual" -> MANUAL;
			default -> fallback;
		};
	}
}
