package dev.maliks.api.objective;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Counters for quest-style objectives.
 *
 * <p>
 * A tracker is a keyed counter: {@code (player, objective, periodKey)}. Modules
 * that produce events (Rewards, Stats, a voting hook) add progress; modules
 * that offer quests read it. The period key lets a caller scope a counter to a
 * day, week or month ({@code once} for lifetime counters).
 *
 * <p>
 * MaliksRewards registers a built-in JDBC implementation and uses an existing
 * registration if another module (such as MaliksStats) provides one first.
 */
public interface ObjectiveTracker {

	/** Name of the implementation, used in diagnostics. */
	String name();

	/** Current value, or {@code 0} when no progress was recorded. */
	CompletableFuture<Long> progress(UUID player, String objective, String periodKey);

	/** Adds {@code delta} and returns the new value. */
	CompletableFuture<Long> add(UUID player, String objective, String periodKey, long delta);

	/** Replaces the value and returns the stored result. */
	CompletableFuture<Long> set(UUID player, String objective, String periodKey, long amount);

	CompletableFuture<Void> reset(UUID player, String objective, String periodKey);
}
