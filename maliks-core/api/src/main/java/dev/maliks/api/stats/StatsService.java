package dev.maliks.api.stats;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Suite-wide activity counters: what a player did, per time window.
 *
 * <p>
 * MaliksStats provides the implementation. Other modules look the service up
 * through {@code api.services().find(StatsService.class)} or use
 * {@link #findOrNoop(dev.maliks.api.MaliksServices)}, so a missing MaliksStats
 * never breaks a consumer — increments vanish and every read answers zero or
 * empty.
 *
 * <p>
 * A counter is a free-form id such as {@code block.STONE}, {@code kill.ZOMBIE},
 * {@code craft.IRON_PICKAXE}, {@code death}, {@code join} or
 * {@code playtime-seconds}. All methods are asynchronous and never throw
 * synchronously; the returned futures complete on storage threads.
 *
 * <p>
 * Consumers that award progress (Jobs, Rewards objectives, quest plugins)
 * should call {@link #increment(UUID, String, long)} instead of registering
 * their own block and entity listeners; MaliksStats is the suite's single
 * activity listener.
 */
public interface StatsService {

	/**
	 * Adds {@code delta} to the counter for all tracked windows (lifetime plus the
	 * current day, week and month). Fire-and-forget; batching happens inside the
	 * implementation.
	 */
	CompletableFuture<Void> increment(UUID player, String counter, long delta);

	/**
	 * The player's value for the counter in the given window; {@code 0} if none.
	 */
	CompletableFuture<Long> get(UUID player, String counter, StatsPeriod period);

	/**
	 * Top {@code limit} players for the counter in the given window, highest value
	 * first.
	 */
	CompletableFuture<List<StatEntry>> leaderboard(String counter, StatsPeriod period, int limit);

	/**
	 * All counter ids the player has a non-zero value for in the window, highest
	 * first; used to build player overview pages.
	 */
	CompletableFuture<List<CounterValue>> countersOf(UUID player, StatsPeriod period);

	/**
	 * Excludes the player from the idle playtime clock until unpaused. AFK-style
	 * modules call this; it never throws and is safe to call for unknown players.
	 */
	void setPlaytimePaused(UUID player, boolean paused);

	/** True when the player is currently excluded from the playtime clock. */
	boolean isPlaytimePaused(UUID player);

	/** The service to use when MaliksStats is absent. */
	static StatsService noop() {
		return new StatsService() {

			@Override
			public CompletableFuture<Void> increment(UUID player, String counter, long delta) {
				return CompletableFuture.completedFuture(null);
			}

			@Override
			public CompletableFuture<Long> get(UUID player, String counter, StatsPeriod period) {
				return CompletableFuture.completedFuture(0L);
			}

			@Override
			public CompletableFuture<List<StatEntry>> leaderboard(String counter, StatsPeriod period, int limit) {
				return CompletableFuture.completedFuture(List.of());
			}

			@Override
			public CompletableFuture<List<CounterValue>> countersOf(UUID player, StatsPeriod period) {
				return CompletableFuture.completedFuture(List.of());
			}

			@Override
			public void setPlaytimePaused(UUID player, boolean paused) {
				// Nothing to pause without a playtime clock.
			}

			@Override
			public boolean isPlaytimePaused(UUID player) {
				return false;
			}
		};
	}

	/**
	 * Finds the registered implementation or returns {@link #noop()}.
	 *
	 * @param services
	 *            Core's service registry, {@code api.services()}
	 */
	static StatsService findOrNoop(dev.maliks.api.MaliksServices services) {
		return Optional.ofNullable(services).flatMap(registry -> registry.find(StatsService.class))
				.orElseGet(StatsService::noop);
	}
}
