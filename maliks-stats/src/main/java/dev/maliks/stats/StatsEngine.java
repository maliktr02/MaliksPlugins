package dev.maliks.stats;

import dev.maliks.api.stats.CounterIncrementedEvent;
import dev.maliks.api.stats.CounterValue;
import dev.maliks.api.stats.StatEntry;
import dev.maliks.api.stats.StatsPeriod;
import dev.maliks.api.stats.StatsService;
import dev.maliks.stats.storage.StatsRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Buffered counter engine behind {@link StatsService}.
 *
 * <p>
 * Increments land in memory and reach the database in batched transactions
 * ({@link #flush()}), so breaking ten thousand blocks writes ten thousand
 * buffered adds and one round trip. Reads merge the stored value with the
 * pending buffer, so a value is never seen to go backwards across a flush.
 *
 * <p>
 * The engine is free of Bukkit types; the plugin wires listeners and timers
 * around it. The date supplier exists so tests can pin period buckets.
 */
public final class StatsEngine implements StatsService {

	private record Key(UUID player, String counter) {
	}

	private final StatsRepository repository;
	private final Supplier<LocalDate> today;
	private final Consumer<Throwable> failureLogger;
	private final Consumer<CounterIncrementedEvent> listener;
	private final ConcurrentHashMap<Key, LongAdder> buffer = new ConcurrentHashMap<>();
	private final Set<UUID> pausedPlayers = ConcurrentHashMap.newKeySet();

	public StatsEngine(StatsRepository repository, Supplier<LocalDate> today, Consumer<Throwable> failureLogger) {
		this(repository, today, failureLogger, event -> {
			// No activity feed by default.
		});
	}

	/**
	 * @param listener
	 *            fed with every buffered increment; the plugin forwards these to
	 *            the Core event bus as {@link CounterIncrementedEvent}s
	 */
	public StatsEngine(StatsRepository repository, Supplier<LocalDate> today, Consumer<Throwable> failureLogger,
			Consumer<CounterIncrementedEvent> listener) {
		this.repository = repository;
		this.today = today;
		this.failureLogger = failureLogger;
		this.listener = listener;
	}

	// ---------------------------------------------------------------- write

	@Override
	public CompletableFuture<Void> increment(UUID player, String counter, long delta) {
		if (player == null || counter == null || counter.isBlank() || delta == 0) {
			return CompletableFuture.completedFuture(null);
		}
		buffer.computeIfAbsent(new Key(player, counter), ignored -> new LongAdder()).add(delta);
		try {
			listener.accept(new CounterIncrementedEvent(player, counter, delta));
		} catch (RuntimeException failure) {
			failureLogger.accept(failure);
		}
		return CompletableFuture.completedFuture(null);
	}

	/**
	 * Drains the buffer and writes every pending increment as four window rows
	 * (lifetime plus the current day, week and month) in one transaction.
	 */
	public CompletableFuture<Void> flush() {
		if (buffer.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		LocalDate now = today.get();
		List<StatsRepository.Row> rows = new ArrayList<>();
		for (Key key : List.copyOf(buffer.keySet())) {
			LongAdder adder = buffer.remove(key);
			if (adder == null) {
				continue;
			}
			long delta = adder.sum();
			if (delta == 0) {
				continue;
			}
			for (StatsPeriod period : StatsPeriod.values()) {
				rows.add(new StatsRepository.Row(key.player(), key.counter(), period.key(), period.bucket(now), delta));
			}
		}
		if (rows.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		return repository.addAll(rows).exceptionally(failure -> {
			failureLogger.accept(failure);
			return null;
		});
	}

	// ------------------------------------------------------------------ read

	@Override
	public CompletableFuture<Long> get(UUID player, String counter, StatsPeriod period) {
		return repository.get(player, counter, period.key(), period.bucket(today.get()))
				.thenApply(stored -> stored + pending(player, counter));
	}

	@Override
	public CompletableFuture<List<StatEntry>> leaderboard(String counter, StatsPeriod period, int limit) {
		int size = Math.max(1, limit);
		return repository.top(counter, period.key(), period.bucket(today.get()), size * 3).thenApply(stored -> {
			Map<UUID, Long> merged = new HashMap<>();
			for (StatEntry entry : stored) {
				merged.put(entry.player(), entry.value());
			}
			for (Map.Entry<Key, LongAdder> pendingEntry : buffer.entrySet()) {
				Key key = pendingEntry.getKey();
				if (key.counter().equals(counter)) {
					merged.merge(key.player(), pendingEntry.getValue().sum(), Long::sum);
				}
			}
			return merged.entrySet().stream().filter(entry -> entry.getValue() > 0)
					.sorted(Map.Entry.<UUID, Long>comparingByValue(Comparator.reverseOrder())
							.thenComparing(Map.Entry.comparingByKey()))
					.limit(size).map(entry -> new StatEntry(entry.getKey(), entry.getValue())).toList();
		});
	}

	@Override
	public CompletableFuture<List<CounterValue>> countersOf(UUID player, StatsPeriod period) {
		return repository.countersOf(player, period.key(), period.bucket(today.get()), Integer.MAX_VALUE)
				.thenApply(stored -> {
					Map<String, Long> merged = new HashMap<>();
					for (CounterValue value : stored) {
						merged.put(value.counter(), value.value());
					}
					for (Map.Entry<Key, LongAdder> pending : buffer.entrySet()) {
						if (pending.getKey().player().equals(player)) {
							merged.merge(pending.getKey().counter(), pending.getValue().sum(), Long::sum);
						}
					}
					return merged.entrySet().stream().filter(entry -> entry.getValue() > 0)
							.sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
									.thenComparing(Map.Entry.comparingByKey()))
							.map(entry -> new CounterValue(entry.getKey(), entry.getValue())).toList();
				});
	}

	/** Every counter id seen in the buffer or the database, alphabetical. */
	public CompletableFuture<List<String>> distinctCounters(int limit) {
		List<String> pending = buffer.keySet().stream().map(Key::counter).distinct().toList();
		return repository.distinctCounters(limit * 2).thenApply(stored -> {
			Set<String> merged = new java.util.TreeSet<>(stored);
			merged.addAll(pending);
			return merged.stream().limit(limit).toList();
		});
	}

	// ---------------------------------------------------------------- manage

	@Override
	public void setPlaytimePaused(UUID player, boolean paused) {
		if (player == null) {
			return;
		}
		if (paused) {
			pausedPlayers.add(player);
		} else {
			pausedPlayers.remove(player);
		}
	}

	@Override
	public boolean isPlaytimePaused(UUID player) {
		return player != null && pausedPlayers.contains(player);
	}

	/**
	 * Clears stored and pending values for one counter, or all with {@code null}.
	 */
	public CompletableFuture<Integer> wipe(UUID player, String counter) {
		buffer.keySet()
				.removeIf(key -> key.player().equals(player) && (counter == null || key.counter().equals(counter)));
		return repository.wipe(player, counter);
	}

	/** Deletes expired day/week/month windows older than {@code retentionDays}. */
	public int purgeExpired(int retentionDays) {
		if (retentionDays <= 0) {
			return 0;
		}
		LocalDate cutoff = today.get().minusDays(retentionDays);
		int deleted = 0;
		for (StatsPeriod period : List.of(StatsPeriod.DAY, StatsPeriod.WEEK, StatsPeriod.MONTH)) {
			try {
				deleted += repository.purge(period.key(), period.bucket(cutoff)).join();
			} catch (RuntimeException failure) {
				failureLogger.accept(failure);
			}
		}
		return deleted;
	}

	// --------------------------------------------------------------- helpers

	/** Not part of the interface: the underlying storage for tests and admin. */
	public StatsRepository repository() {
		return repository;
	}

	private long pending(UUID player, String counter) {
		LongAdder adder = buffer.get(new Key(player, counter));
		return adder == null ? 0L : adder.sum();
	}
}
