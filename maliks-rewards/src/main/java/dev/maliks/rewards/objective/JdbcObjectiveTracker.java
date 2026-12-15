package dev.maliks.rewards.objective;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.objective.ObjectiveTracker;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Built-in {@link ObjectiveTracker} backed by {@code rewards_objectives}.
 *
 * <p>
 * Used when no other module (such as MaliksStats) has already registered a
 * tracker. Increments run inside a transaction so the returned amount always
 * includes the increment that was just applied.
 */
public final class JdbcObjectiveTracker implements ObjectiveTracker {

	private final MaliksStorage storage;

	public JdbcObjectiveTracker(MaliksStorage storage) {
		this.storage = Objects.requireNonNull(storage, "storage");
	}

	@Override
	public String name() {
		return "maliks-rewards";
	}

	@Override
	public CompletableFuture<Long> progress(UUID player, String objective, String periodKey) {
		String period = normalizePeriod(periodKey);
		return storage
				.queryFirst("SELECT amount FROM rewards_objectives WHERE uuid = ? AND objective = ? AND period_key = ?",
						resultSet -> resultSet.getLong(1), player, validateObjective(objective), period)
				.thenApply(found -> found.orElse(0L));
	}

	@Override
	public CompletableFuture<Long> add(UUID player, String objective, String periodKey, long delta) {
		Objects.requireNonNull(player, "player");
		String key = validateObjective(objective);
		String period = normalizePeriod(periodKey);
		long now = System.currentTimeMillis();
		return storage.transaction(executor -> {
			executor.update(upsertSql("add"), player, key, period, delta, now);
			List<Long> rows = executor.query(
					"SELECT amount FROM rewards_objectives WHERE uuid = ? AND objective = ? AND period_key = ?",
					resultSet -> resultSet.getLong(1), player, key, period);
			return rows.isEmpty() ? delta : rows.get(0);
		});
	}

	@Override
	public CompletableFuture<Long> set(UUID player, String objective, String periodKey, long amount) {
		Objects.requireNonNull(player, "player");
		String key = validateObjective(objective);
		String period = normalizePeriod(periodKey);
		long now = System.currentTimeMillis();
		return storage.transaction(executor -> {
			executor.update(upsertSql("set"), player, key, period, amount, now);
			return amount;
		});
	}

	@Override
	public CompletableFuture<Void> reset(UUID player, String objective, String periodKey) {
		Objects.requireNonNull(player, "player");
		String key = validateObjective(objective);
		String period = normalizePeriod(periodKey);
		return storage.update("DELETE FROM rewards_objectives WHERE uuid = ? AND objective = ? AND period_key = ?",
				player, key, period).thenApply(rows -> null);
	}

	private String upsertSql(String mode) {
		String dialect = storage.dialect() == null ? "sqlite" : storage.dialect().toLowerCase(java.util.Locale.ROOT);
		if ("mysql".equals(dialect)) {
			String update = "add".equals(mode) ? "amount = amount + VALUES(amount)" : "amount = VALUES(amount)";
			return "INSERT INTO rewards_objectives (uuid, objective, period_key, amount, updated_at) "
					+ "VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE " + update + ", updated_at = VALUES(updated_at)";
		}
		String amountExpression;
		if ("add".equals(mode)) {
			amountExpression = "postgres".equals(dialect)
					? "rewards_objectives.amount + excluded.amount"
					: "amount + excluded.amount";
		} else {
			amountExpression = "excluded.amount";
		}
		return "INSERT INTO rewards_objectives (uuid, objective, period_key, amount, updated_at) "
				+ "VALUES (?, ?, ?, ?, ?) ON CONFLICT (uuid, objective, period_key) DO UPDATE SET amount = "
				+ amountExpression + ", updated_at = excluded.updated_at";
	}

	private static String validateObjective(String objective) {
		Objects.requireNonNull(objective, "objective");
		String trimmed = objective.trim();
		if (trimmed.isEmpty() || trimmed.length() > 128) {
			throw new IllegalArgumentException("Objective must be 1-128 characters");
		}
		return trimmed;
	}

	private static String normalizePeriod(String periodKey) {
		if (periodKey == null || periodKey.isBlank()) {
			return "once";
		}
		String trimmed = periodKey.trim();
		if (trimmed.length() > 64) {
			throw new IllegalArgumentException("Period key must be at most 64 characters");
		}
		return trimmed;
	}
}
