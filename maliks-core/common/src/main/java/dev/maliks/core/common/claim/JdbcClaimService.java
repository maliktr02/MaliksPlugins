package dev.maliks.core.common.claim;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.claim.ClaimRecord;
import dev.maliks.api.claim.ClaimResult;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.claim.ClaimStatus;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * {@link ClaimService} backed by the {@code reward_claims} table.
 *
 * <p>
 * Relies on the composite primary key {@code (uuid, reward_key, period_key)}
 * for idempotency instead of a read-then-write check, so two concurrent claims
 * can never both succeed even across servers.
 */
public final class JdbcClaimService implements ClaimService {

	private static final int MAX_KEY_LENGTH = 128;
	private static final int MAX_PERIOD_LENGTH = 64;
	private static final int MAX_HISTORY = 500;

	private final MaliksStorage storage;

	public JdbcClaimService(MaliksStorage storage) {
		this.storage = Objects.requireNonNull(storage, "storage");
	}

	@Override
	public CompletableFuture<ClaimResult> claim(UUID player, String rewardKey, String periodKey) {
		Objects.requireNonNull(player, "player");
		String key = validate(rewardKey, "rewardKey", MAX_KEY_LENGTH);
		String period = validate(periodKey, "periodKey", MAX_PERIOD_LENGTH);
		long now = System.currentTimeMillis();

		return storage
				.insert("INSERT INTO reward_claims (uuid, reward_key, period_key, claimed_at) VALUES (?, ?, ?, ?)",
						player, key, period, now)
				.handle((ignored, failure) -> {
					if (failure == null) {
						return new ClaimResult(ClaimStatus.CLAIMED, now);
					}
					Throwable cause = unwrap(failure);
					if (cause instanceof SQLException sql && isUniqueViolation(sql)) {
						return new ClaimResult(ClaimStatus.ALREADY_CLAIMED, now);
					}
					throw wrap(failure);
				}).thenCompose(result -> {
					if (result.status() == ClaimStatus.ALREADY_CLAIMED) {
						return existingTimestamp(player, key, period, result.claimedAt())
								.thenApply(stamped -> new ClaimResult(ClaimStatus.ALREADY_CLAIMED, stamped));
					}
					return CompletableFuture.completedFuture(result);
				});
	}

	@Override
	public CompletableFuture<Boolean> isClaimed(UUID player, String rewardKey, String periodKey) {
		Objects.requireNonNull(player, "player");
		String key = validate(rewardKey, "rewardKey", MAX_KEY_LENGTH);
		String period = validate(periodKey, "periodKey", MAX_PERIOD_LENGTH);
		return storage.queryFirst("SELECT 1 FROM reward_claims WHERE uuid = ? AND reward_key = ? AND period_key = ?",
				resultSet -> Boolean.TRUE, player, key, period).thenApply(Optional::isPresent);
	}

	@Override
	public CompletableFuture<List<ClaimRecord>> history(UUID player, int limit) {
		Objects.requireNonNull(player, "player");
		int bounded = Math.max(1, Math.min(MAX_HISTORY, limit));
		String sql = "SELECT uuid, reward_key, period_key, claimed_at FROM reward_claims WHERE uuid = ? "
				+ "ORDER BY claimed_at DESC LIMIT ?";
		return storage.query(sql, resultSet -> new ClaimRecord(UUID.fromString(resultSet.getString(1)),
				resultSet.getString(2), resultSet.getString(3), resultSet.getLong(4)), player, bounded);
	}

	@Override
	public CompletableFuture<Boolean> revoke(UUID player, String rewardKey, String periodKey) {
		Objects.requireNonNull(player, "player");
		String key = validate(rewardKey, "rewardKey", MAX_KEY_LENGTH);
		String period = validate(periodKey, "periodKey", MAX_PERIOD_LENGTH);
		return storage.update("DELETE FROM reward_claims WHERE uuid = ? AND reward_key = ? AND period_key = ?", player,
				key, period).thenApply(rows -> rows > 0);
	}

	@Override
	public CompletableFuture<Integer> revokeAll(UUID player, String rewardKey) {
		Objects.requireNonNull(player, "player");
		String key = validate(rewardKey, "rewardKey", MAX_KEY_LENGTH);
		return storage.update("DELETE FROM reward_claims WHERE uuid = ? AND reward_key = ?", player, key);
	}

	private CompletableFuture<Long> existingTimestamp(UUID player, String key, String period, long fallback) {
		return storage
				.queryFirst("SELECT claimed_at FROM reward_claims WHERE uuid = ? AND reward_key = ? AND period_key = ?",
						resultSet -> resultSet.getLong(1), player, key, period)
				.thenApply(found -> found.orElse(fallback));
	}

	private static String validate(String value, String name, int maxLength) {
		Objects.requireNonNull(value, name);
		String trimmed = value.trim();
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException(name + " must not be blank");
		}
		if (trimmed.length() > maxLength) {
			throw new IllegalArgumentException(name + " must be at most " + maxLength + " characters");
		}
		return trimmed;
	}

	/** True for a primary-key / unique-constraint violation on any dialect. */
	public static boolean isUniqueViolation(SQLException exception) {
		List<Throwable> chain = new ArrayList<>();
		Throwable current = exception;
		while (current != null && !chain.contains(current)) {
			chain.add(current);
			current = current.getCause();
		}
		for (Throwable cause : chain) {
			if (cause instanceof SQLException sql) {
				String state = sql.getSQLState();
				if (state != null && state.startsWith("23")) {
					return true;
				}
				String message = sql.getMessage();
				if (message != null) {
					String lower = message.toLowerCase(java.util.Locale.ROOT);
					if (lower.contains("unique") || lower.contains("duplicate")
							|| lower.contains("constraint failed")) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static Throwable unwrap(Throwable failure) {
		Throwable current = failure;
		while ((current instanceof CompletionException || current instanceof java.util.concurrent.ExecutionException)
				&& current.getCause() != null) {
			current = current.getCause();
		}
		return current;
	}

	private static CompletionException wrap(Throwable failure) {
		return failure instanceof CompletionException completion ? completion : new CompletionException(failure);
	}
}
