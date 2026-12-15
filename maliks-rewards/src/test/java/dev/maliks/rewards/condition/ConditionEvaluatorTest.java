package dev.maliks.rewards.condition;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.rewards.config.Condition;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConditionEvaluatorTest {

	private static final ConditionContext CONTEXT = new ConditionContext() {
		@Override
		public boolean hasPermission(String node) {
			return Set.of("vip").contains(node);
		}

		@Override
		public long playtimeMinutes() {
			return 120;
		}

		@Override
		public BigDecimal balance() {
			return new BigDecimal("500.00");
		}
	};

	@Test
	void emptyConditionListMatchesEveryone() {
		assertThat(ConditionEvaluator.matches(List.of(), null)).isTrue();
	}

	@Test
	void requiresEveryCondition() {
		List<Condition> passing = List.of(new Condition("permission", "vip"), new Condition("playtime-minutes", "120"),
				new Condition("balance-min", "500"));
		assertThat(ConditionEvaluator.matches(passing, CONTEXT)).isTrue();

		assertThat(ConditionEvaluator.matches(List.of(new Condition("playtime-minutes", "121")), CONTEXT)).isFalse();
		assertThat(ConditionEvaluator.matches(List.of(new Condition("balance-min", "500.01")), CONTEXT)).isFalse();
		assertThat(ConditionEvaluator.matches(List.of(new Condition("permission", "staff")), CONTEXT)).isFalse();
	}

	@Test
	void unknownTypeOrMalformedValueNeverMatches() {
		assertThat(ConditionEvaluator.matches(List.of(new Condition("world", "world")), CONTEXT)).isFalse();
		assertThat(ConditionEvaluator.matches(List.of(new Condition("playtime-minutes", "lots")), CONTEXT)).isFalse();
		assertThat(ConditionEvaluator.matches(List.of(new Condition("balance-min", "lots")), CONTEXT)).isFalse();
	}
}
