package dev.maliks.rewards.quest;

import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.claim.ClaimStatus;
import dev.maliks.api.objective.ObjectiveTracker;
import dev.maliks.rewards.api.QuestClaimResult;
import dev.maliks.rewards.api.QuestClaimStatus;
import dev.maliks.rewards.api.QuestStatus;
import dev.maliks.rewards.config.QuestDefinition;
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

/**
 * Quest progress and claims.
 *
 * <p>
 * Progress lives in the {@link ObjectiveTracker} under the quest's period key;
 * the reward itself is guarded by the core claim ledger with key
 * {@code quest:<id>}. When a quest is configured for auto-claim, reaching the
 * target claims it once and only once.
 */
public final class QuestService {

	private final Map<String, QuestDefinition> quests;
	private final boolean autoClaim;
	private final ObjectiveTracker tracker;
	private final ClaimService claims;
	private final DayPeriod periods;
	private final Clock clock;
	private final PermissionTester permissions;
	private final GrantSink sink;

	public QuestService(Map<String, QuestDefinition> quests, boolean autoClaim, ObjectiveTracker tracker,
			ClaimService claims, DayPeriod periods, Clock clock, PermissionTester permissions, GrantSink sink) {
		this.quests = quests;
		this.autoClaim = autoClaim;
		this.tracker = Objects.requireNonNull(tracker, "tracker");
		this.claims = Objects.requireNonNull(claims, "claims");
		this.periods = Objects.requireNonNull(periods, "periods");
		this.clock = Objects.requireNonNull(clock, "clock");
		this.permissions = permissions;
		this.sink = Objects.requireNonNull(sink, "sink");
	}

	public Map<String, QuestDefinition> definitions() {
		return quests;
	}

	public QuestDefinition definition(String questId) {
		return questId == null ? null : quests.get(questId.trim().toLowerCase(Locale.ROOT));
	}

	public CompletableFuture<List<QuestStatus>> statuses(UUID player) {
		Objects.requireNonNull(player, "player");
		CompletableFuture<List<QuestStatus>> chain = CompletableFuture.completedFuture(new ArrayList<>());
		for (QuestDefinition definition : quests.values()) {
			chain = chain.thenCompose(list -> {
				String periodKey = periods.key(definition.period(), clock.instant());
				CompletableFuture<Long> progress = tracker.progress(player, definition.objective(), periodKey);
				CompletableFuture<Boolean> claimed = claims.isClaimed(player, rewardKey(definition), periodKey);
				return progress.thenCombine(claimed, (value, isClaimed) -> {
					list.add(new QuestStatus(definition.id(), definition.objective(), value, definition.target(),
							periodKey, isClaimed));
					return list;
				});
			});
		}
		return chain;
	}

	public CompletableFuture<QuestClaimResult> claim(UUID player, String questId) {
		Objects.requireNonNull(player, "player");
		String wanted = questId == null ? "" : questId.trim().toLowerCase(Locale.ROOT);
		QuestDefinition definition = quests.get(wanted);
		if (definition == null) {
			return CompletableFuture.completedFuture(new QuestClaimResult(QuestClaimStatus.UNKNOWN, wanted, 0, 0));
		}
		if (!PermissionTester.allows(permissions, player, definition.permission())) {
			return CompletableFuture.completedFuture(
					new QuestClaimResult(QuestClaimStatus.NO_PERMISSION, definition.id(), 0, definition.target()));
		}
		String periodKey = periods.key(definition.period(), clock.instant());
		return tracker.progress(player, definition.objective(), periodKey).thenCompose(progress -> {
			if (progress < definition.target()) {
				return CompletableFuture.completedFuture(new QuestClaimResult(QuestClaimStatus.INCOMPLETE,
						definition.id(), progress, definition.target()));
			}
			return claims.claim(player, rewardKey(definition), periodKey).thenApply(result -> {
				if (result.status() == ClaimStatus.ALREADY_CLAIMED) {
					return new QuestClaimResult(QuestClaimStatus.ALREADY_CLAIMED, definition.id(), progress,
							definition.target());
				}
				sink.grant(player, rewardKey(definition), definition.grant(),
						Map.of("quest", definition.id(), "progress", String.valueOf(progress), "target",
								String.valueOf(definition.target()), "period", periodKey));
				return new QuestClaimResult(QuestClaimStatus.CLAIMED, definition.id(), progress, definition.target());
			});
		});
	}

	/**
	 * Adds progress to every quest watching {@code objective}.
	 *
	 * @return claim results produced by auto-claim, in quest declaration order
	 */
	public CompletableFuture<List<QuestClaimResult>> addProgress(UUID player, String objective, long delta) {
		Objects.requireNonNull(player, "player");
		if (delta <= 0 || objective == null || objective.isBlank()) {
			return CompletableFuture.completedFuture(List.of());
		}
		String key = objective.trim();
		List<QuestDefinition> matching = new ArrayList<>();
		for (QuestDefinition definition : quests.values()) {
			if (definition.objective().equalsIgnoreCase(key)) {
				matching.add(definition);
			}
		}
		if (matching.isEmpty()) {
			return CompletableFuture.completedFuture(List.of());
		}
		CompletableFuture<List<QuestClaimResult>> chain = CompletableFuture.completedFuture(new ArrayList<>());
		for (QuestDefinition definition : matching) {
			String periodKey = periods.key(definition.period(), clock.instant());
			chain = chain.thenCompose(
					results -> tracker.add(player, definition.objective(), periodKey, delta).thenCompose(progress -> {
						if (progress < definition.target() || !autoClaim) {
							return CompletableFuture.completedFuture(results);
						}
						return claims.isClaimed(player, rewardKey(definition), periodKey).thenCompose(already -> {
							if (already) {
								return CompletableFuture.completedFuture(results);
							}
							return claim(player, definition.id()).thenApply(result -> {
								results.add(result);
								return results;
							});
						});
					}));
		}
		return chain;
	}

	private static String rewardKey(QuestDefinition definition) {
		return "quest:" + definition.id();
	}
}
