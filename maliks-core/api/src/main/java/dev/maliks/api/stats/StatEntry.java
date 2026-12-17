package dev.maliks.api.stats;

import java.util.UUID;

/**
 * One row of a leaderboard: the player and its value for the queried counter,
 * period and bucket.
 *
 * <p>
 * Names are deliberately not part of the row; display names depend on the
 * context (nick, prefix, locale) and belong to the consumer.
 */
public record StatEntry(UUID player, long value) {
}
