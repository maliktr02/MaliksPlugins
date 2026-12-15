package dev.maliks.rewards.period;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.WeekFields;
import java.util.Locale;
import java.util.Objects;

/**
 * Calculates period keys for claims and streaks.
 *
 * <p>
 * A daily period starts at {@code resetHour} in the configured time zone, so a
 * reset hour of {@code 4} still counts 03:00 as the previous day. Weekly keys
 * use ISO weeks and monthly keys use the calendar month.
 */
public final class DayPeriod {

	private final ZoneId zone;
	private final int resetHour;

	public DayPeriod(ZoneId zone, int resetHour) {
		this.zone = Objects.requireNonNull(zone, "zone");
		this.resetHour = Math.max(0, Math.min(23, resetHour));
	}

	public ZoneId zone() {
		return zone;
	}

	public int resetHour() {
		return resetHour;
	}

	/** The period date for the given instant. */
	public LocalDate periodDate(Instant instant) {
		ZonedDateTime local = instant.atZone(zone).minusHours(resetHour);
		return local.toLocalDate();
	}

	public String dailyKey(Instant instant) {
		return periodDate(instant).toString();
	}

	public String weeklyKey(Instant instant) {
		LocalDate date = periodDate(instant);
		WeekFields iso = WeekFields.ISO;
		int year = date.get(iso.weekBasedYear());
		int week = date.get(iso.weekOfWeekBasedYear());
		return year + "-W" + String.format(Locale.ROOT, "%02d", week);
	}

	public String monthlyKey(Instant instant) {
		LocalDate date = periodDate(instant);
		return date.getYear() + "-" + String.format(Locale.ROOT, "%02d", date.getMonthValue());
	}

	public String key(PeriodType type, Instant instant) {
		return switch (type) {
			case ONCE -> "once";
			case DAILY -> dailyKey(instant);
			case WEEKLY -> weeklyKey(instant);
			case MONTHLY -> monthlyKey(instant);
		};
	}

	/** The daily key immediately before {@code todayKey}. */
	public String previousDailyKey(String todayKey) {
		return LocalDate.parse(todayKey).minusDays(1).toString();
	}
}
