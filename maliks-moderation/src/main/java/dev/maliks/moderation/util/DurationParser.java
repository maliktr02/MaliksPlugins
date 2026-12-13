package dev.maliks.moderation.util;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and formats compact durations such as {@code 1d12h}, {@code 30m} or
 * {@code 2w}.
 *
 * <p>
 * Supported units: {@code s} seconds, {@code m} minutes, {@code h} hours,
 * {@code d} days, {@code w} weeks, {@code mo} months (30 days) and {@code y}
 * years (365 days). Units may be combined and repeated; order does not matter.
 */
public final class DurationParser {

	private static final Pattern TOKEN = Pattern.compile("(\\d{1,7})\\s*(mo|y|w|d|h|m|s)");
	private static final Duration MAX = Duration.ofDays(3650);

	private DurationParser() {
	}

	/**
	 * Parses a duration.
	 *
	 * @return the parsed duration, or {@code null} when the input is blank, has an
	 *         unknown unit, leaves trailing characters or is zero
	 */
	public static Duration parse(String input) {
		if (input == null) {
			return null;
		}
		String normalized = input.trim().toLowerCase(Locale.ROOT).replace(" ", "");
		if (normalized.isEmpty()) {
			return null;
		}

		Matcher matcher = TOKEN.matcher(normalized);
		long seconds = 0L;
		int index = 0;
		while (matcher.find()) {
			if (matcher.start() != index) {
				return null;
			}
			index = matcher.end();
			long value = Long.parseLong(matcher.group(1));
			seconds = Math.addExact(seconds, Math.multiplyExact(value, unitSeconds(matcher.group(2))));
			if (seconds > MAX.getSeconds()) {
				return null;
			}
		}
		if (index != normalized.length() || seconds <= 0) {
			return null;
		}
		return Duration.ofSeconds(seconds);
	}

	private static long unitSeconds(String unit) {
		return switch (unit) {
			case "s" -> 1L;
			case "m" -> 60L;
			case "h" -> 3600L;
			case "d" -> 86400L;
			case "w" -> 604800L;
			case "mo" -> 2592000L;
			case "y" -> 31536000L;
			default -> throw new IllegalArgumentException("Unknown unit: " + unit);
		};
	}

	/**
	 * Formats a duration as at most two units, e.g. {@code 2d 3h} or {@code 45m}.
	 */
	public static String format(Duration duration) {
		if (duration == null) {
			return "permanent";
		}
		long seconds = Math.max(0L, duration.getSeconds());
		if (seconds == 0L) {
			return "0s";
		}
		long days = seconds / 86400L;
		seconds %= 86400L;
		long hours = seconds / 3600L;
		seconds %= 3600L;
		long minutes = seconds / 60L;
		seconds %= 60L;

		StringBuilder builder = new StringBuilder();
		append(builder, days, "d");
		append(builder, hours, "h");
		append(builder, minutes, "m");
		append(builder, seconds, "s");
		return builder.toString();
	}

	private static void append(StringBuilder builder, long value, String unit) {
		if (value <= 0 || builder.length() > 0 && builder.indexOf(" ") >= 0) {
			return;
		}
		if (builder.length() > 0) {
			builder.append(' ');
		}
		builder.append(value).append(unit);
	}
}
