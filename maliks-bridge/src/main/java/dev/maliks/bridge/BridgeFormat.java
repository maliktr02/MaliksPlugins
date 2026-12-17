package dev.maliks.bridge;

import java.util.Locale;
import java.util.Map;

/**
 * Discord-side text assembly: {@code {placeholder}} substitution, verb and
 * duration wording. Pure functions so they are unit-testable without Bukkit.
 */
public final class BridgeFormat {

	private BridgeFormat() {
	}

	/**
	 * Replaces every {@code {key}} occurrence with its value; missing keys stay.
	 */
	public static String apply(String format, Map<String, String> values) {
		String result = format;
		for (Map.Entry<String, String> entry : values.entrySet()) {
			if (entry.getValue() != null) {
				result = result.replace("{" + entry.getKey() + "}", entry.getValue());
			}
		}
		return result;
	}

	/** Past-tense verb for a punishment type ({@code BAN} → {@code banned}). */
	public static String verb(String type) {
		if (type == null) {
			return "punished";
		}
		return switch (type.toUpperCase(Locale.ROOT)) {
			case "BAN" -> "banned";
			case "MUTE" -> "muted";
			case "WARN" -> "warned";
			case "KICK" -> "kicked";
			default -> type.toLowerCase(Locale.ROOT);
		};
	}

	/**
	 * Human duration wording for Discord.
	 *
	 * @param expiresAt
	 *            epoch millis, or {@code null} for permanent
	 */
	public static String duration(Long expiresAt, long now) {
		if (expiresAt == null) {
			return "permanent";
		}
		long remaining = expiresAt - now;
		if (remaining <= 0) {
			return "expiring";
		}
		long totalMinutes = remaining / 60_000L;
		long days = totalMinutes / 1_440L;
		long hours = totalMinutes % 1_440L / 60L;
		long minutes = totalMinutes % 60L;
		StringBuilder builder = new StringBuilder();
		if (days > 0) {
			builder.append(days).append('d');
		}
		if (hours > 0) {
			if (builder.length() > 0) {
				builder.append(' ');
			}
			builder.append(hours).append('h');
		}
		if (minutes > 0 || builder.length() == 0) {
			if (builder.length() > 0) {
				builder.append(' ');
			}
			builder.append(minutes).append("m");
		}
		return builder.toString();
	}
}
