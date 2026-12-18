package dev.maliks.mail.storage;

import dev.maliks.api.MaliksStorage;
import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the mail_messages table. */
public final class MailRepository {

	/** One stored message. {@code readAt} is null while the mail is unread. */
	public record Row(long id, UUID sender, String body, long moneyCents, long createdAt, Long readAt,
			boolean claimed) {
	}

	private static final String COLUMNS = "id, sender, body, money_cents, created_at, read_at, claimed";

	private final MaliksStorage storage;

	public MailRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Stores one message and returns its generated id. */
	public CompletableFuture<Long> insert(UUID sender, UUID recipient, String body, long moneyCents) {
		return storage.insert(
				"INSERT INTO mail_messages (sender, recipient, body, money_cents, created_at)"
						+ " VALUES (?, ?, ?, ?, ?)",
				sender.toString(), recipient.toString(), body, moneyCents, System.currentTimeMillis());
	}

	/** Newest-first page of one player's inbox. */
	public CompletableFuture<List<Row>> inbox(UUID recipient, int limit, int offset) {
		return storage.query(
				"SELECT " + COLUMNS + " FROM mail_messages WHERE recipient = ? ORDER BY id DESC" + " LIMIT ? OFFSET ?",
				MailRepository::mapRow, recipient.toString(), limit, offset);
	}

	public CompletableFuture<Integer> count(UUID recipient) {
		return storage.queryFirst("SELECT COUNT(*) FROM mail_messages WHERE recipient = ?",
				resultSet -> resultSet.getInt(1), recipient.toString()).thenApply(count -> count.orElse(0));
	}

	public CompletableFuture<Integer> unreadCount(UUID recipient) {
		return storage.queryFirst("SELECT COUNT(*) FROM mail_messages WHERE recipient = ? AND read_at IS NULL",
				resultSet -> resultSet.getInt(1), recipient.toString()).thenApply(count -> count.orElse(0));
	}

	/** One message owned by the recipient. */
	public CompletableFuture<Optional<Row>> find(UUID recipient, long id) {
		return storage.queryFirst("SELECT " + COLUMNS + " FROM mail_messages WHERE recipient = ? AND id = ?",
				MailRepository::mapRow, recipient.toString(), id);
	}

	/** Marks one unread message as read; returns how many rows changed. */
	public CompletableFuture<Integer> markRead(long id) {
		return storage.update("UPDATE mail_messages SET read_at = ? WHERE id = ? AND read_at IS NULL",
				System.currentTimeMillis(), id);
	}

	/**
	 * Atomically takes ownership of the message's money; true only for the caller
	 * that flipped the flag, so the payout happens exactly once.
	 */
	public CompletableFuture<Boolean> claimMoney(long id) {
		return storage
				.update("UPDATE mail_messages SET claimed = 1 WHERE id = ? AND claimed = 0 AND money_cents > 0", id)
				.thenApply(changed -> changed == 1);
	}

	/** Releases a claimed payout after the economy deposit failed. */
	public CompletableFuture<Integer> unclaimMoney(long id) {
		return storage.update("UPDATE mail_messages SET claimed = 0 WHERE id = ?", id);
	}

	public CompletableFuture<Integer> delete(UUID recipient, long id) {
		return storage.update("DELETE FROM mail_messages WHERE recipient = ? AND id = ?", recipient.toString(), id);
	}

	public CompletableFuture<Integer> clear(UUID recipient) {
		return storage.update("DELETE FROM mail_messages WHERE recipient = ?", recipient.toString());
	}

	private static Row mapRow(ResultSet resultSet) throws java.sql.SQLException {
		long readAt = resultSet.getLong("read_at");
		Long read = resultSet.wasNull() ? null : readAt;
		return new Row(resultSet.getLong("id"), UUID.fromString(resultSet.getString("sender")),
				resultSet.getString("body"), resultSet.getLong("money_cents"), resultSet.getLong("created_at"), read,
				resultSet.getInt("claimed") == 1);
	}
}
