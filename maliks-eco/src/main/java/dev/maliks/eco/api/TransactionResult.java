package dev.maliks.eco.api;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Outcome of an economy operation.
 *
 * @param success
 *            whether the operation was applied
 * @param balance
 *            balance after the operation (current balance on failure)
 * @param reason
 *            failure reason; {@code null} for successful operations
 */
public record TransactionResult(boolean success, BigDecimal balance, FailureReason reason) {

	public TransactionResult {
		Objects.requireNonNull(balance, "balance");
	}

	public static TransactionResult success(BigDecimal balance) {
		return new TransactionResult(true, balance, null);
	}

	public static TransactionResult failure(FailureReason reason, BigDecimal balance) {
		return new TransactionResult(false, balance, reason);
	}
}
