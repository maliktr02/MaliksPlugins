package dev.maliks.rewards.condition;

import java.math.BigDecimal;

/** The player facts a condition can inspect. */
public interface ConditionContext {

	boolean hasPermission(String node);

	/** Total play time in whole minutes. */
	long playtimeMinutes();

	/** Economy balance, or zero when no economy provider is available. */
	BigDecimal balance();
}
