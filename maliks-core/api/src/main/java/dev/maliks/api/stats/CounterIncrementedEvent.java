package dev.maliks.api.stats;

import java.util.UUID;

/**
 * Published on the Core event bus every time MaliksStats buffers an increment.
 *
 * <p>
 * This is the suite's single activity feed: consumers such as MaliksJobs award
 * XP from these events instead of registering their own block, entity and
 * fishing listeners. Delivery follows the {@code MaliksEvents} contract and is
 * asynchronous, so handlers run off the main thread and must schedule any
 * main-thread work themselves.
 *
 * <p>
 * The event marks buffered increments, not written rows: the value reaches the
 * database later, batched. Consumers that need the total should read through
 * {@link StatsService}, not accumulate the deltas. Counter ids matching
 * {@code jobs-xp.*} are reserved for MaliksJobs' own mirrored XP totals;
 * consumers must ignore them to avoid feedback loops.
 *
 * @param player
 *            the player whose counter changed
 * @param counter
 *            the counter id, e.g. {@code block.STONE} or {@code kill.ZOMBIE}
 * @param delta
 *            the amount added (negative for corrections)
 */
public record CounterIncrementedEvent(UUID player, String counter, long delta) {
}
