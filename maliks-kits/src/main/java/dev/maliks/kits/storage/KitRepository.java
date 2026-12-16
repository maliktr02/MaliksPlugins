package dev.maliks.kits.storage;

import dev.maliks.api.MaliksStorage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to kit cooldowns. */
public final class KitRepository {

	private final MaliksStorage storage;

	public KitRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Last claim timestamp in epoch millis, or {@code -1} when never claimed. */
	public CompletableFuture<Long> lastUsed(UUID player, String kitId) {
		return storage
				.queryFirst("SELECT last_used_at FROM kit_cooldowns WHERE player_uuid = ? AND kit_id = ?",
						resultSet -> resultSet.getLong(1), player.toString(), kitId)
				.thenApply(value -> value.orElse(-1L));
	}

	/**
	 * Last claim timestamps of every cooldown kit a player has used, keyed by kit
	 * id.
	 */
	public CompletableFuture<Map<String, Long>> usage(UUID player) {
		return storage
				.query("SELECT kit_id, last_used_at FROM kit_cooldowns WHERE player_uuid = ?",
						resultSet -> Map.entry(resultSet.getString(1), resultSet.getLong(2)), player.toString())
				.thenApply(rows -> {
					Map<String, Long> result = new LinkedHashMap<>();
					for (Map.Entry<String, Long> row : rows) {
						result.put(row.getKey(), row.getValue());
					}
					return result;
				});
	}

	/**
	 * Records a kit use only when the cooldown has elapsed. The check and the
	 * update run in one transaction, so two servers or a double click cannot both
	 * claim the same window.
	 *
	 * @param now
	 *            current time in epoch millis
	 * @param cooldownMillis
	 *            required gap; {@code 0} always allows the claim
	 * @return true when the use was recorded, false while still on cooldown
	 */
	public CompletableFuture<Boolean> tryUse(UUID player, String kitId, long now, long cooldownMillis) {
		return storage.transaction(executor -> {
			Optional<Long> existing = executor.queryFirst(
					"SELECT last_used_at FROM kit_cooldowns WHERE player_uuid = ? AND kit_id = ?",
					resultSet -> resultSet.getLong(1), player.toString(), kitId);
			if (existing.isPresent()) {
				if (cooldownMillis > 0L && now - existing.get() < cooldownMillis) {
					return false;
				}
				executor.update("UPDATE kit_cooldowns SET last_used_at = ? WHERE player_uuid = ? AND kit_id = ?", now,
						player.toString(), kitId);
				return true;
			}
			executor.update("INSERT INTO kit_cooldowns (player_uuid, kit_id, last_used_at) VALUES (?, ?, ?)",
					player.toString(), kitId, now);
			return true;
		});
	}

	public CompletableFuture<Void> clear(UUID player, String kitId) {
		return storage
				.update("DELETE FROM kit_cooldowns WHERE player_uuid = ? AND kit_id = ?", player.toString(), kitId)
				.thenApply(affected -> null);
	}

	public CompletableFuture<Void> clearAll(UUID player) {
		return storage.update("DELETE FROM kit_cooldowns WHERE player_uuid = ?", player.toString())
				.thenApply(affected -> null);
	}
}
