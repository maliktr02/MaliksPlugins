package dev.maliks.moderation.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Formats epoch millis for staff-facing history output. */
public final class TimeFormat {

	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
			.withZone(ZoneId.systemDefault());

	private TimeFormat() {
	}

	/** Formats epoch millis in the server's time zone. */
	public static String date(long epochMillis) {
		return FORMAT.format(Instant.ofEpochMilli(epochMillis));
	}
}
