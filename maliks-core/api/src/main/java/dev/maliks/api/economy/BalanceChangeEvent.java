package dev.maliks.api.economy;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Event published when an account balance changes.
 *
 * @param uuid
 *            the affected player
 * @param currency
 *            currency key
 * @param oldBalance
 *            previous balance
 * @param newBalance
 *            new balance
 * @param reason
 *            reason for the change, e.g. {@code pay}, {@code admin-give}
 * @param actor
 *            the player performing the operation; {@code null} for system
 *            operations
 */
public record BalanceChangeEvent(UUID uuid, String currency, BigDecimal oldBalance, BigDecimal newBalance,
		String reason, UUID actor) {

	public BalanceChangeEvent {
		Objects.requireNonNull(uuid, "uuid");
		Objects.requireNonNull(currency, "currency");
		Objects.requireNonNull(oldBalance, "oldBalance");
		Objects.requireNonNull(newBalance, "newBalance");
		Objects.requireNonNull(reason, "reason");
	}

	/** Balance change amount (positive or negative). */
	public BigDecimal delta() {
		return newBalance.subtract(oldBalance);
	}
}
