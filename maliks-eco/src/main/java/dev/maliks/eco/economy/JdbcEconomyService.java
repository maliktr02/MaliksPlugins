package dev.maliks.eco.economy;

import dev.maliks.api.MaliksEvents;
import dev.maliks.api.MaliksStorage;
import dev.maliks.api.MaliksStorage.SqlExecutor;
import dev.maliks.api.economy.BalanceChangeEvent;
import dev.maliks.eco.api.EconomyService;
import dev.maliks.eco.api.FailureReason;
import dev.maliks.eco.api.TransactionResult;
import dev.maliks.eco.config.EcoSettings;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Economy service backed by JDBC.
 *
 * <p>
 * Balance changes are applied in a single database transaction and every change
 * is written to the {@code eco_transactions} table. Transfers are protected by
 * an idempotency key.
 */
public final class JdbcEconomyService implements EconomyService {

	private static final Pattern CURRENCY_KEY = Pattern.compile("[a-z0-9_-]{1,32}");
	private static final int SCALE = 2;

	private final MaliksStorage storage;
	private final EcoSettings settings;
	private final MaliksEvents events;
	private final Logger logger;

	public JdbcEconomyService(MaliksStorage storage, EcoSettings settings, MaliksEvents events, Logger logger) {
		this.storage = Objects.requireNonNull(storage, "storage");
		this.settings = Objects.requireNonNull(settings, "settings");
		this.events = Objects.requireNonNull(events, "events");
		this.logger = Objects.requireNonNull(logger, "logger");
	}

	@Override
	public String defaultCurrency() {
		return settings.currency();
	}

	@Override
	public CompletableFuture<BigDecimal> balance(UUID uuid, String currency) {
		Objects.requireNonNull(uuid, "uuid");
		return storage
				.queryFirst("SELECT balance FROM eco_accounts WHERE uuid = ? AND currency = ?",
						resultSet -> resultSet.getBigDecimal(1), uuid, currency)
				.thenApply(found -> found.orElse(BigDecimal.ZERO.setScale(SCALE, RoundingMode.DOWN)))
				.exceptionally(error -> {
					logger.log(Level.SEVERE, "Could not read balance: " + uuid, error);
					return BigDecimal.ZERO;
				});
	}

	@Override
	public CompletableFuture<Boolean> has(UUID uuid, String currency, BigDecimal amount) {
		BigDecimal normalized = normalize(amount);
		if (normalized.signum() <= 0) {
			return CompletableFuture.completedFuture(true);
		}
		return balance(uuid, currency).thenApply(current -> current.compareTo(normalized) >= 0);
	}

	@Override
	public CompletableFuture<Boolean> accountExists(UUID uuid, String currency) {
		return storage
				.queryFirst("SELECT 1 FROM eco_accounts WHERE uuid = ? AND currency = ?",
						resultSet -> resultSet.getInt(1), uuid, currency)
				.thenApply(Optional::isPresent).exceptionally(error -> false);
	}

	/** Creates the account with the starting balance if it does not exist yet. */
	@Override
	public CompletableFuture<Void> ensureAccount(UUID uuid, String currency) {
		return storage.transaction(transaction -> {
			ensureAccount(transaction, uuid, currency);
			return Boolean.TRUE;
		}).thenAccept(ignored -> {
		}).exceptionally(error -> {
			logger.log(Level.WARNING, "Could not create the account: " + uuid, error);
			return null;
		});
	}

	@Override
	public CompletableFuture<TransactionResult> set(UUID uuid, String currency, BigDecimal amount, String reason) {
		return resultOf(uuid, currency, reason, null, storage.transaction(transaction -> {
			BigDecimal normalized = normalize(amount);
			if (normalized.signum() < 0) {
				throw new EconomyFailure(FailureReason.INVALID_AMOUNT, BigDecimal.ZERO);
			}
			ensureCurrency(currency);
			ensureAccount(transaction, uuid, currency);
			BigDecimal before = lock(transaction, uuid, currency);
			enforceMax(normalized, before);
			apply(transaction, uuid, currency, normalized);
			logTransaction(transaction, uuid, currency, normalized, normalized, "set", reason);
			return new BalanceChange(uuid, currency, before, normalized);
		}));
	}

	@Override
	public CompletableFuture<TransactionResult> deposit(UUID uuid, String currency, BigDecimal amount, String reason) {
		return resultOf(uuid, currency, reason, null, storage.transaction(transaction -> {
			BigDecimal normalized = normalize(amount);
			requirePositive(normalized);
			ensureCurrency(currency);
			ensureAccount(transaction, uuid, currency);
			BigDecimal before = lock(transaction, uuid, currency);
			BigDecimal after = before.add(normalized);
			enforceMax(after, before);
			apply(transaction, uuid, currency, after);
			logTransaction(transaction, uuid, currency, normalized, after, "deposit", reason);
			return new BalanceChange(uuid, currency, before, after);
		}));
	}

	@Override
	public CompletableFuture<TransactionResult> withdraw(UUID uuid, String currency, BigDecimal amount, String reason) {
		return resultOf(uuid, currency, reason, null, storage.transaction(transaction -> {
			BigDecimal normalized = normalize(amount);
			requirePositive(normalized);
			ensureCurrency(currency);
			ensureAccount(transaction, uuid, currency);
			BigDecimal before = lock(transaction, uuid, currency);
			if (before.compareTo(normalized) < 0) {
				throw new EconomyFailure(FailureReason.INSUFFICIENT_FUNDS, before);
			}
			BigDecimal after = before.subtract(normalized);
			apply(transaction, uuid, currency, after);
			logTransaction(transaction, uuid, currency, normalized.negate(), after, "withdraw", reason);
			return new BalanceChange(uuid, currency, before, after);
		}));
	}

	@Override
	public CompletableFuture<TransactionResult> transfer(UUID from, UUID to, String currency, BigDecimal amount,
			UUID actor, String idempotencyKey) {
		Objects.requireNonNull(from, "from");
		Objects.requireNonNull(to, "to");
		if (from.equals(to)) {
			return CompletableFuture
					.completedFuture(TransactionResult.failure(FailureReason.SELF_TRANSFER, BigDecimal.ZERO));
		}
		String rawKey = idempotencyKey == null || idempotencyKey.isBlank()
				? UUID.randomUUID().toString()
				: idempotencyKey.trim();
		String key = rawKey.length() > 128 ? rawKey.substring(0, 128) : rawKey;

		CompletableFuture<BalanceChange[]> future = storage.transaction(transaction -> {
			BigDecimal normalized = normalize(amount);
			requirePositive(normalized);
			ensureCurrency(currency);

			if (transaction.queryFirst("SELECT 1 FROM eco_transfers WHERE idempotency_key = ?",
					resultSet -> resultSet.getInt(1), key).isPresent()) {
				throw new EconomyFailure(FailureReason.DUPLICATE_OPERATION, null);
			}

			ensureAccount(transaction, from, currency);
			ensureAccount(transaction, to, currency);

			BigDecimal fromBefore = lock(transaction, from, currency);
			if (fromBefore.compareTo(normalized) < 0) {
				throw new EconomyFailure(FailureReason.INSUFFICIENT_FUNDS, fromBefore);
			}
			BigDecimal toBefore = lock(transaction, to, currency);
			BigDecimal fromAfter = fromBefore.subtract(normalized);
			BigDecimal toAfter = toBefore.add(normalized);
			enforceMax(toAfter, toBefore);

			long now = System.currentTimeMillis();
			apply(transaction, from, currency, fromAfter);
			apply(transaction, to, currency, toAfter);

			transaction.update(
					"INSERT INTO eco_transfers (idempotency_key, from_uuid, to_uuid, currency, amount, created_at)"
							+ " VALUES (?, ?, ?, ?, ?, ?)",
					key, from, to, currency, normalized, now);

			logTransaction(transaction, from, currency, normalized.negate(), fromAfter, "pay-out", key);
			logTransaction(transaction, to, currency, normalized, toAfter, "pay-in", key);

			return new BalanceChange[]{new BalanceChange(from, currency, fromBefore, fromAfter),
					new BalanceChange(to, currency, toBefore, toAfter)};
		});

		return future.handle((changes, error) -> {
			if (error != null) {
				return failureResult(error);
			}
			publish(changes[0], "pay", actor);
			publish(changes[1], "pay", actor);
			return TransactionResult.success(changes[0].after());
		});
	}

	@Override
	public CompletableFuture<List<BalanceEntry>> top(String currency, int limit) {
		int bounded = Math.max(1, Math.min(100, limit));
		return storage.query("SELECT uuid, balance FROM eco_accounts WHERE currency = ? ORDER BY balance DESC LIMIT ?",
				resultSet -> new BalanceEntry(UUID.fromString(resultSet.getString(1)), resultSet.getBigDecimal(2)),
				currency, bounded);
	}

	@Override
	public CompletableFuture<List<TransactionRecord>> history(UUID uuid, String currency, int limit) {
		int bounded = Math.max(1, Math.min(100, limit));
		return storage.query(
				"SELECT id, uuid, amount, balance_after, type, reference, created_at FROM eco_transactions"
						+ " WHERE uuid = ? AND currency = ? ORDER BY id DESC LIMIT ?",
				resultSet -> new TransactionRecord(resultSet.getLong(1), UUID.fromString(resultSet.getString(2)),
						resultSet.getBigDecimal(3), resultSet.getBigDecimal(4), resultSet.getString(5),
						resultSet.getString(6), resultSet.getLong(7)),
				uuid, currency, bounded);
	}

	private CompletableFuture<TransactionResult> resultOf(UUID uuid, String currency, String reason, UUID actor,
			CompletableFuture<BalanceChange> future) {
		return future.handle((change, error) -> {
			if (error != null) {
				return failureResult(error);
			}
			publish(change, reason, actor);
			return TransactionResult.success(change.after());
		});
	}

	private TransactionResult failureResult(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof EconomyFailure failure) {
			BigDecimal balance = failure.balance() == null ? BigDecimal.ZERO : failure.balance();
			return TransactionResult.failure(failure.reason(), balance);
		}
		logger.log(Level.SEVERE, "Economy operation failed", cause);
		return TransactionResult.failure(FailureReason.STORAGE_ERROR, BigDecimal.ZERO);
	}

	private void publish(BalanceChange change, String reason, UUID actor) {
		try {
			events.publish(new BalanceChangeEvent(change.uuid(), change.currency(), change.before(), change.after(),
					reason, actor));
		} catch (RuntimeException exception) {
			logger.log(Level.WARNING, "Could not publish the balance event", exception);
		}
	}

	private void ensureAccount(SqlExecutor transaction, UUID uuid, String currency) throws SQLException {
		transaction.update(DialectSql.insertIgnoredAccount(storage.dialect()), uuid, currency,
				settings.startingBalance().setScale(SCALE, RoundingMode.DOWN), System.currentTimeMillis());
	}

	private BigDecimal lock(SqlExecutor transaction, UUID uuid, String currency) throws SQLException {
		Optional<BigDecimal> found = transaction.queryFirst(DialectSql.lockAccount(storage.dialect()),
				resultSet -> resultSet.getBigDecimal(1), uuid, currency);
		return found.orElse(BigDecimal.ZERO.setScale(SCALE, RoundingMode.DOWN));
	}

	private void apply(SqlExecutor transaction, UUID uuid, String currency, BigDecimal balance) throws SQLException {
		transaction.update(DialectSql.updateBalance(storage.dialect()), balance, System.currentTimeMillis(), uuid,
				currency);
	}

	private void logTransaction(SqlExecutor transaction, UUID uuid, String currency, BigDecimal amount,
			BigDecimal balanceAfter, String type, String reference) throws SQLException {
		transaction.update(
				"INSERT INTO eco_transactions" + " (uuid, currency, amount, balance_after, type, reference, created_at)"
						+ " VALUES (?, ?, ?, ?, ?, ?, ?)",
				uuid, currency, amount, balanceAfter, type, reference, System.currentTimeMillis());
	}

	private void enforceMax(BigDecimal balance, BigDecimal current) {
		if (balance.compareTo(settings.maxBalance()) > 0) {
			throw new EconomyFailure(FailureReason.LIMIT_EXCEEDED, current);
		}
	}

	private static void requirePositive(BigDecimal amount) {
		if (amount == null || amount.signum() <= 0) {
			throw new EconomyFailure(FailureReason.INVALID_AMOUNT, BigDecimal.ZERO);
		}
	}

	private static void ensureCurrency(String currency) {
		if (currency == null || !CURRENCY_KEY.matcher(currency).matches()) {
			throw new EconomyFailure(FailureReason.INVALID_AMOUNT, BigDecimal.ZERO);
		}
	}

	private static BigDecimal normalize(BigDecimal amount) {
		if (amount == null) {
			throw new EconomyFailure(FailureReason.INVALID_AMOUNT, BigDecimal.ZERO);
		}
		return amount.setScale(SCALE, RoundingMode.DOWN);
	}
}
