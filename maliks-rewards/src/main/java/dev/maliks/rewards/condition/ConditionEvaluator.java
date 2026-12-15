package dev.maliks.rewards.condition;

import dev.maliks.rewards.config.Condition;
import java.math.BigDecimal;
import java.util.List;

/** Evaluates the condition list of a {@code conditional} reward. */
public final class ConditionEvaluator {

	private ConditionEvaluator() {
	}

	/** True when every condition matches. An empty list always matches. */
	public static boolean matches(List<Condition> conditions, ConditionContext context) {
		if (conditions == null || conditions.isEmpty()) {
			return true;
		}
		if (context == null) {
			return false;
		}
		for (Condition condition : conditions) {
			if (!matches(condition, context)) {
				return false;
			}
		}
		return true;
	}

	private static boolean matches(Condition condition, ConditionContext context) {
		return switch (condition.type()) {
			case "permission" -> context.hasPermission(condition.value());
			case "playtime-minutes" -> context.playtimeMinutes() >= parseLong(condition.value());
			case "balance-min" -> context.balance().compareTo(parseDecimal(condition.value())) >= 0;
			default -> false;
		};
	}

	private static long parseLong(String value) {
		try {
			return Long.parseLong(value.trim());
		} catch (RuntimeException exception) {
			return Long.MAX_VALUE;
		}
	}

	private static BigDecimal parseDecimal(String value) {
		try {
			return new BigDecimal(value.trim());
		} catch (RuntimeException exception) {
			return new BigDecimal("1e30");
		}
	}
}
