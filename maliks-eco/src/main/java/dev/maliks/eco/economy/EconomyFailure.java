package dev.maliks.eco.economy;

import dev.maliks.eco.api.FailureReason;
import java.math.BigDecimal;

/**
 * Internal exception carrying a {@link FailureReason} and, when available, the
 * balance at the time of the failure.
 */
final class EconomyFailure extends RuntimeException {

	private final FailureReason reason;
	private final BigDecimal balance;

	EconomyFailure(FailureReason reason, BigDecimal balance) {
		super(reason.name(), null, false, false);
		this.reason = reason;
		this.balance = balance;
	}

	FailureReason reason() {
		return reason;
	}

	BigDecimal balance() {
		return balance;
	}
}
