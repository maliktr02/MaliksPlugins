package dev.maliks.chat.storage;

import dev.maliks.api.MaliksStorage;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the chat_channels table. */
public final class ChatRepository {

	private final MaliksStorage storage;

	public ChatRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** The stored channel id of one player, or {@code null} when none. */
	public CompletableFuture<String> find(UUID player) {
		return storage
				.queryFirst("SELECT channel FROM chat_channels WHERE player = ?",
						resultSet -> resultSet.getString("channel"), player.toString())
				.thenApply(stored -> stored.orElse(null));
	}

	/** Inserts or overwrites the active channel of one player. */
	public CompletableFuture<Void> set(UUID player, String channel) {
		long now = System.currentTimeMillis();
		String sql = "mysql".equals(storage.dialect())
				? "INSERT INTO chat_channels (player, channel, updated_at) VALUES (?, ?, ?)"
						+ " ON DUPLICATE KEY UPDATE channel = VALUES(channel), updated_at = VALUES(updated_at)"
				: "INSERT INTO chat_channels (player, channel, updated_at) VALUES (?, ?, ?)"
						+ " ON CONFLICT (player) DO UPDATE SET channel = excluded.channel,"
						+ " updated_at = excluded.updated_at";
		return storage.update(sql, player.toString(), channel, now).thenApply(ignored -> null);
	}

	/** Forgets one player's stored channel. */
	public CompletableFuture<Integer> delete(UUID player) {
		return storage.update("DELETE FROM chat_channels WHERE player = ?", player.toString());
	}
}
