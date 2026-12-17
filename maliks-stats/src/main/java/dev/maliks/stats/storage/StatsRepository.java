package dev.maliks.stats.storage;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.stats.CounterValue;
import dev.maliks.api.stats.StatEntry;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the stats_counters table. */
public final class StatsRepository {

	/** One increment for one concrete row of the counter table. */
	public record Row(UUID player, String counter, String period, String bucket, long delta) {
	}

	private final MaliksStorage storage;

	public StatsRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Adds every row's delta inside one transaction. */
	public CompletableFuture<Void> addAll(List<Row> rows) {
		if (rows.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		long now = System.currentTimeMillis();
		String sql = upsertSql();
		return storage.transaction(executor -> {
			for (Row row : rows) {
				executor.update(sql, row.player().toString(), row.counter(), row.period(), row.bucket(), row.delta(),
						now);
			}
			return null;
		});
	}

	/** The stored value for one exact row; zero when the row does not exist. */
	public CompletableFuture<Long> get(UUID player, String counter, String period, String bucket) {
		return storage
				.queryFirst(
						"SELECT value FROM stats_counters"
								+ " WHERE player = ? AND counter = ? AND period = ? AND bucket = ?",
						resultSet -> resultSet.getLong("value"), player.toString(), counter, period, bucket)
				.thenApply(value -> value.orElse(0L));
	}

	/** The stored counters of one player in one window, highest first. */
	public CompletableFuture<List<CounterValue>> countersOf(UUID player, String period, String bucket, int limit) {
		return storage.query(
				"SELECT counter, value FROM stats_counters"
						+ " WHERE player = ? AND period = ? AND bucket = ? AND value > 0"
						+ " ORDER BY value DESC, counter ASC" + " LIMIT ?",
				resultSet -> new CounterValue(resultSet.getString("counter"), resultSet.getLong("value")),
				player.toString(), period, bucket, limit);
	}

	/** Counter ids with any lifetime activity, alphabetical, capped. */
	public CompletableFuture<List<String>> distinctCounters(int limit) {
		return storage.query("SELECT DISTINCT counter FROM stats_counters ORDER BY counter ASC LIMIT ?",
				resultSet -> resultSet.getString("counter"), limit);
	}

	/** Top players for one exact window, highest first. */
	public CompletableFuture<List<StatEntry>> top(String counter, String period, String bucket, int limit) {
		return storage.query(
				"SELECT player, value FROM stats_counters"
						+ " WHERE counter = ? AND period = ? AND bucket = ? AND value > 0" + " ORDER BY value DESC"
						+ " LIMIT ?",
				resultSet -> new StatEntry(UUID.fromString(resultSet.getString("player")), resultSet.getLong("value")),
				counter, period, bucket, limit);
	}

	/**
	 * Deletes one counter, or every counter when {@code counter} is {@code null}.
	 */
	public CompletableFuture<Integer> wipe(UUID player, String counter) {
		return counter == null
				? storage.update("DELETE FROM stats_counters WHERE player = ?", player.toString())
				: storage.update("DELETE FROM stats_counters WHERE player = ? AND counter = ?", player.toString(),
						counter);
	}

	/** Removes expired window rows; the lifetime bucket is never touched. */
	public CompletableFuture<Integer> purge(String period, String keepFromBucket) {
		return storage.update("DELETE FROM stats_counters WHERE period = ? AND bucket < ?", period, keepFromBucket);
	}

	private String upsertSql() {
		return switch (storage.dialect()) {
			case "mysql" -> "INSERT INTO stats_counters (player, counter, period, bucket, value, updated_at)"
					+ " VALUES (?, ?, ?, ?, ?, ?)" + " ON DUPLICATE KEY UPDATE value = value + VALUES(value),"
					+ " updated_at = VALUES(updated_at)";
			default -> "INSERT INTO stats_counters (player, counter, period, bucket, value, updated_at)"
					+ " VALUES (?, ?, ?, ?, ?, ?)" + " ON CONFLICT (player, counter, period, bucket)"
					+ " DO UPDATE SET value = stats_counters.value + excluded.value,"
					+ " updated_at = excluded.updated_at";
		};
	}
}
