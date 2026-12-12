package dev.maliks.eco.economy;

import dev.maliks.eco.api.FailureReason;
import java.math.BigDecimal;

/**
 * {@link FailureReason} ve (varsa) işlem anındaki bakiyeyi taşıyan iç istisna.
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
