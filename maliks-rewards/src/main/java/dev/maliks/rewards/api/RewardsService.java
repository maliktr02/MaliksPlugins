package dev.maliks.rewards.api;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Public runtime API of MaliksRewards.
 *
 * <p>
 * Resolve it through the service registry:
 *
 * <pre>{@code
 * RewardsService rewards = api.services().find(RewardsService.class).orElse(null);
 * rewards.addObjectiveProgress(playerId, "vote", 1);
 * }</pre>
 */
public interface RewardsService {

	/** Current daily state, including whether today's reward is still open. */
	CompletableFuture<DailyStatus> dailyStatus(UUID player);

	/** Claims today's daily reward. Idempotent through the core claim ledger. */
	CompletableFuture<DailyClaimResult> claimDaily(UUID player);

	/** All configured quests with this player's progress in the current period. */
	CompletableFuture<List<QuestStatus>> quests(UUID player);

	/** Claims a completed quest reward. */
	CompletableFuture<QuestClaimResult> claimQuest(UUID player, String questId);

	/** Redeems a code. */
	CompletableFuture<CodeResult> redeemCode(UUID player, String code);

	/**
	 * Adds progress to an objective key. Every quest watching the objective gets
	 * the increment; completed quests are auto-claimed when configured.
	 */
	CompletableFuture<Void> addObjectiveProgress(UUID player, String objective, long amount);
}
