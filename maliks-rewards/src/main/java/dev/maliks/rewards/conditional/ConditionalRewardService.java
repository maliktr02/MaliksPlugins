package dev.maliks.rewards.conditional;

import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.claim.ClaimStatus;
import dev.maliks.rewards.condition.ConditionContext;
import dev.maliks.rewards.condition.ConditionEvaluator;
import dev.maliks.rewards.config.ConditionalReward;
import dev.maliks.rewards.config.Trigger;
import dev.maliks.rewards.period.DayPeriod;
import dev.maliks.rewards.util.GrantSink;
import dev.maliks.rewards.util.PermissionTester;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Condition-based rewards: checked against playtime, permission and balance.
 */
public final class ConditionalRewardService {

	private final Map<String, ConditionalReward> rewards;
	private final ClaimService claims;
	private final DayPeriod periods;
	private final Clock clock;
	private final PermissionTester permissions;
	private final Function<UUID, ConditionContext> contexts;
	private final GrantSink sink;

	public ConditionalRewardService(Map<String, ConditionalReward> rewards, ClaimService claims, DayPeriod periods,
			Clock clock, PermissionTester permissions, Function<UUID, ConditionContext> contexts, GrantSink sink) {
		this.rewards = rewards;
		this.claims = Objects.requireNonNull(claims, "claims");
		this.periods = Objects.requireNonNull(periods, "periods");
		this.clock = Objects.requireNonNull(clock, "clock");
		this.permissions = permissions;
		this.contexts = Objects.requireNonNull(contexts, "contexts");
		this.sink = Objects.requireNonNull(sink, "sink");
	}

	public Map<String, ConditionalReward> definitions() {
		return rewards;
	}

	public List<ConditionalReward> joinRewards() {
		List<ConditionalReward> result = new ArrayList<>();
		for (ConditionalReward reward : rewards.values()) {
			if (reward.trigger() == Trigger.JOIN) {
				result.add(reward);
			}
		}
		return result;
	}

	public CompletableFuture<List<ConditionalStatus>> statuses(UUID player) {
		Objects.requireNonNull(player, "player");
		ConditionContext context = contexts.apply(player);
		CompletableFuture<List<ConditionalStatus>> chain = CompletableFuture.completedFuture(new ArrayList<>());
		for (ConditionalReward reward : rewards.values()) {
			String periodKey = periods.key(reward.period(), clock.instant());
			boolean eligible = PermissionTester.allows(permissions, player, reward.permission())
					&& ConditionEvaluator.matches(reward.conditions(), context);
			chain = chain.thenCompose(
					list -> claims.isClaimed(player, "conditional:" + reward.id(), periodKey).thenApply(claimed -> {
						list.add(new ConditionalStatus(reward.id(), claimed, eligible && !claimed));
						return list;
					}));
		}
		return chain;
	}

	public CompletableFuture<ConditionalClaimResult> claim(UUID player, String rewardId) {
		Objects.requireNonNull(player, "player");
		String id = rewardId == null ? "" : rewardId.trim().toLowerCase(Locale.ROOT);
		ConditionalReward reward = rewards.get(id);
		if (reward == null) {
			return CompletableFuture.completedFuture(new ConditionalClaimResult(ConditionalClaimStatus.UNKNOWN, id));
		}
		if (!PermissionTester.allows(permissions, player, reward.permission())) {
			return CompletableFuture
					.completedFuture(new ConditionalClaimResult(ConditionalClaimStatus.NO_PERMISSION, id));
		}
		ConditionContext context = contexts.apply(player);
		if (!ConditionEvaluator.matches(reward.conditions(), context)) {
			return CompletableFuture.completedFuture(new ConditionalClaimResult(ConditionalClaimStatus.LOCKED, id));
		}
		String periodKey = periods.key(reward.period(), clock.instant());
		return claims.claim(player, "conditional:" + id, periodKey).thenApply(result -> {
			if (result.status() == ClaimStatus.ALREADY_CLAIMED) {
				return new ConditionalClaimResult(ConditionalClaimStatus.ALREADY_CLAIMED, id);
			}
			sink.grant(player, "conditional:" + id, reward.grant(), Map.of("reward", id, "period", periodKey));
			return new ConditionalClaimResult(ConditionalClaimStatus.CLAIMED, id);
		});
	}
}
