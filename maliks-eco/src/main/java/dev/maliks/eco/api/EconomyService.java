package dev.maliks.eco.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Economy service. Every method is asynchronous, so the main server thread is
 * never blocked.
 *
 * <p>
 * The currency is named explicitly on every operation, so adding multi-currency
 * support later will not invalidate existing data.
 */
public interface EconomyService {

	/** Key of the default currency. */
	String defaultCurrency();

	/** Balance of an account; zero when the account does not exist. */
	CompletableFuture<BigDecimal> balance(UUID uuid, String currency);

	default CompletableFuture<BigDecimal> balance(UUID uuid) {
		return balance(uuid, defaultCurrency());
	}

	/** Does the account hold at least {@code amount}? */
	CompletableFuture<Boolean> has(UUID uuid, String currency, BigDecimal amount);

	/**
	 * Does an account row exist? (Returns {@code true} even when the balance is
	 * zero.)
	 */
	CompletableFuture<Boolean> accountExists(UUID uuid, String currency);

	/** Creates the account with the starting balance if it does not exist yet. */
	CompletableFuture<Void> ensureAccount(UUID uuid, String currency);

	/** Overwrites the balance with an exact value (administrative operation). */
	CompletableFuture<TransactionResult> set(UUID uuid, String currency, BigDecimal amount, String reason);

	/** Adds funds. */
	CompletableFuture<TransactionResult> deposit(UUID uuid, String currency, BigDecimal amount, String reason);

	/**
	 * Removes funds. Insufficient funds are reported with
	 * {@link FailureReason#INSUFFICIENT_FUNDS}.
	 */
	CompletableFuture<TransactionResult> withdraw(UUID uuid, String currency, BigDecimal amount, String reason);

	/**
	 * Transfers funds between players.
	 *
	 * @param idempotencyKey
	 *            replaying the same key applies the transfer only once
	 */
	CompletableFuture<TransactionResult> transfer(UUID from, UUID to, String currency, BigDecimal amount, UUID actor,
			String idempotencyKey);

	/** Accounts with the highest balances. */
	CompletableFuture<List<BalanceEntry>> top(String currency, int limit);

	/** Transaction history. */
	CompletableFuture<List<TransactionRecord>> history(UUID uuid, String currency, int limit);

	/** A single balance entry. */
	record BalanceEntry(UUID uuid, BigDecimal balance) {
	}

	/** A single transaction record. */
	record TransactionRecord(long id, UUID uuid, BigDecimal amount, BigDecimal balanceAfter, String type,
			String reference, long createdAt) {
	}
}
