package dev.maliks.kits.util;

/** Formats millisecond durations into short, locale-neutral text. */
public final class Durations {

	private Durations() {
	}

	/**
	 * Formats a duration as days, hours, minutes and seconds, for example
	 * {@code 1d 2h 5m} or {@code 45s}. Returns {@code 0s} for non-positive values.
	 */
	public static String format(long millis) {
		if (millis <= 0L) {
			return "0s";
		}
		long totalSeconds = Math.max(1L, (millis + 999L) / 1000L);
		long days = totalSeconds / 86_400L;
		long hours = (totalSeconds % 86_400L) / 3_600L;
		long minutes = (totalSeconds % 3_600L) / 60L;
		long seconds = totalSeconds % 60L;
		StringBuilder builder = new StringBuilder();
		append(builder, days, "d");
		append(builder, hours, "h");
		append(builder, minutes, "m");
		append(builder, seconds, "s");
		return builder.toString();
	}

	private static void append(StringBuilder builder, long value, String unit) {
		if (value <= 0L) {
			return;
		}
		if (!builder.isEmpty()) {
			builder.append(' ');
		}
		builder.append(value).append(unit);
	}
}
