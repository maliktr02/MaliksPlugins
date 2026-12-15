package dev.maliks.rewards.daily;

import dev.maliks.api.MaliksStorage;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** {@link StreakStore} backed by the {@code rewards_streaks} table. */
public final class JdbcStreakStore implements StreakStore {

	private final MaliksStorage storage;

	public JdbcStreakStore(MaliksStorage storage) {
		this.storage = Objects.requireNonNull(storage, "storage");
	}

	@Override
	public CompletableFuture<StreakState> load(UUID player) {
		return storage
				.queryFirst("SELECT streak, last_period FROM rewards_streaks WHERE uuid = ?",
						resultSet -> new StreakState(resultSet.getInt(1), resultSet.getString(2)), player)
				.thenApply(found -> found.orElse(null));
	}

	@Override
	public CompletableFuture<Void> save(UUID player, int streak, String lastPeriod, long updatedAt) {
		String sql;
		if ("mysql".equalsIgnoreCase(storage.dialect())) {
			sql = "INSERT INTO rewards_streaks (uuid, streak, last_period, updated_at) VALUES (?, ?, ?, ?) "
					+ "ON DUPLICATE KEY UPDATE streak = VALUES(streak), last_period = VALUES(last_period), "
					+ "updated_at = VALUES(updated_at)";
		} else {
			sql = "INSERT INTO rewards_streaks (uuid, streak, last_period, updated_at) VALUES (?, ?, ?, ?) "
					+ "ON CONFLICT (uuid) DO UPDATE SET streak = excluded.streak, "
					+ "last_period = excluded.last_period, updated_at = excluded.updated_at";
		}
		return storage.update(sql, player, streak, lastPeriod, updatedAt).thenApply(rows -> null);
	}

	@Override
	public CompletableFuture<Void> reset(UUID player) {
		return storage.update("DELETE FROM rewards_streaks WHERE uuid = ?", player).thenApply(rows -> null);
	}
}
