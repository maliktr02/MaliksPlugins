package dev.maliks.jobs.storage;

import dev.maliks.api.MaliksStorage;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the jobs_data and jobs_selection tables. */
public final class JobsRepository {

	/** One stored job progress row. */
	public record Row(UUID player, String job, long xp, int level) {
	}

	private final MaliksStorage storage;

	public JobsRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Every stored progress row of one player. */
	public CompletableFuture<List<Row>> loadAll(UUID player) {
		return storage.query(
				"SELECT job, xp, level FROM jobs_data WHERE player = ?", resultSet -> new Row(player,
						resultSet.getString("job"), resultSet.getLong("xp"), resultSet.getInt("level")),
				player.toString());
	}

	/** Writes the given progress rows inside one transaction (last value wins). */
	public CompletableFuture<Void> saveAll(List<Row> rows) {
		if (rows.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		String sql = "mysql".equals(storage.dialect())
				? "INSERT INTO jobs_data (player, job, xp, level, updated_at)"
						+ " VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE xp = VALUES(xp), level = VALUES(level),"
						+ " updated_at = VALUES(updated_at)"
				: "INSERT INTO jobs_data (player, job, xp, level, updated_at) VALUES (?, ?, ?, ?, ?)"
						+ " ON CONFLICT (player, job) DO UPDATE SET xp = excluded.xp, level = excluded.level,"
						+ " updated_at = excluded.updated_at";
		long now = System.currentTimeMillis();
		return storage.transaction(executor -> {
			for (Row row : rows) {
				executor.update(sql, row.player().toString(), row.job(), row.xp(), row.level(), now);
			}
			return null;
		});
	}

	/** The stored job of one player, or {@code null} when they have none. */
	public CompletableFuture<String> findSelection(UUID player) {
		return storage.queryFirst("SELECT job FROM jobs_selection WHERE player = ?",
				resultSet -> resultSet.getString("job"), player.toString()).thenApply(found -> found.orElse(null));
	}

	/** Stores the active job of one player. */
	public CompletableFuture<Void> setSelection(UUID player, String job) {
		long now = System.currentTimeMillis();
		String sql = "mysql".equals(storage.dialect())
				? "INSERT INTO jobs_selection (player, job, updated_at)"
						+ " VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE job = VALUES(job), updated_at = VALUES(updated_at)"
				: "INSERT INTO jobs_selection (player, job, updated_at) VALUES (?, ?, ?)"
						+ " ON CONFLICT (player) DO UPDATE SET job = excluded.job, updated_at = excluded.updated_at";
		return storage.update(sql, player.toString(), job, now).thenApply(ignored -> null);
	}

	/** Clears the stored job of one player. */
	public CompletableFuture<Integer> deleteSelection(UUID player) {
		return storage.update("DELETE FROM jobs_selection WHERE player = ?", player.toString());
	}
}
