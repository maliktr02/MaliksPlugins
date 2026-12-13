package dev.maliks.ac.api;

import java.util.Objects;
import java.util.UUID;

/**
 * One recorded violation.
 *
 * @param player
 *            the flagged player
 * @param playerName
 *            name at the time of the flag
 * @param check
 *            which check fired
 * @param detail
 *            human-readable measurement, e.g. {@code distance 4.21 > 3.70}
 * @param level
 *            violation level after this flag
 * @param timestamp
 *            epoch millis
 */
public record Violation(UUID player, String playerName, CheckType check, String detail, int level, long timestamp) {

	public Violation {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(playerName, "playerName");
		Objects.requireNonNull(check, "check");
		Objects.requireNonNull(detail, "detail");
	}
}
