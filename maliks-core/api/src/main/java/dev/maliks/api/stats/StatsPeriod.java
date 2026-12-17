package dev.maliks.api.stats;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Locale;

/**
 * Time window of a statistic.
 *
 * <p>
 * Every period maps to a bucket key, the primary-key component that groups one
 * player's counter rows for one window. Bucket keys sort lexicographically in
 * the order their windows pass, so retention jobs can compare them as plain
 * strings.
 */
public enum StatsPeriod {

	/** Everything ever counted; never rotates. */
	ALL,
	/** The current server-local day, rotating at midnight. */
	DAY,
	/** The current ISO-8601 week, starting Monday. */
	WEEK,
	/** The current calendar month. */
	MONTH;

	/** The bucket key of the window containing the given date. */
	public String bucket(LocalDate date) {
		return switch (this) {
			case ALL -> "all";
			case DAY -> String.format(Locale.ROOT, "%04d-%02d-%02d", date.getYear(), date.getMonthValue(),
					date.getDayOfMonth());
			case WEEK -> {
				WeekFields iso = WeekFields.ISO;
				yield String.format(Locale.ROOT, "%04d-W%02d", date.get(iso.weekBasedYear()),
						date.get(iso.weekOfWeekBasedYear()));
			}
			case MONTH -> String.format(Locale.ROOT, "%04d-%02d", date.getYear(), date.getMonthValue());
		};
	}

	/** The storage key of the period itself, e.g. {@code week}. */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/**
	 * Parses {@code all|day|daily|week|weekly|month|monthly}, case insensitively.
	 * Returns {@code null} for anything else.
	 */
	public static StatsPeriod parse(String value) {
		if (value == null) {
			return null;
		}
		return switch (value.toLowerCase(Locale.ROOT)) {
			case "all", "total", "lifetime" -> ALL;
			case "day", "daily", "today" -> DAY;
			case "week", "weekly" -> WEEK;
			case "month", "monthly" -> MONTH;
			default -> null;
		};
	}
}
