package dev.maliks.rewards.api;

import dev.maliks.rewards.code.CodeService;
import dev.maliks.rewards.conditional.ConditionalRewardService;
import dev.maliks.rewards.daily.DailyRewardService;
import dev.maliks.rewards.quest.QuestService;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Facade wiring the individual reward services behind {@link RewardsService}.
 */
public final class RewardsServiceImpl implements RewardsService {

	private final DailyRewardService daily;
	private final QuestService quests;
	private final CodeService codes;
	private final ConditionalRewardService conditional;

	public RewardsServiceImpl(DailyRewardService daily, QuestService quests, CodeService codes,
			ConditionalRewardService conditional) {
		this.daily = Objects.requireNonNull(daily, "daily");
		this.quests = Objects.requireNonNull(quests, "quests");
		this.codes = Objects.requireNonNull(codes, "codes");
		this.conditional = Objects.requireNonNull(conditional, "conditional");
	}

	public DailyRewardService dailyService() {
		return daily;
	}

	public QuestService questService() {
		return quests;
	}

	public CodeService codeService() {
		return codes;
	}

	public ConditionalRewardService conditionalService() {
		return conditional;
	}

	@Override
	public CompletableFuture<DailyStatus> dailyStatus(UUID player) {
		return daily.status(player);
	}

	@Override
	public CompletableFuture<DailyClaimResult> claimDaily(UUID player) {
		return daily.claim(player);
	}

	@Override
	public CompletableFuture<List<QuestStatus>> quests(UUID player) {
		return quests.statuses(player);
	}

	@Override
	public CompletableFuture<QuestClaimResult> claimQuest(UUID player, String questId) {
		return quests.claim(player, questId);
	}

	@Override
	public CompletableFuture<CodeResult> redeemCode(UUID player, String code) {
		return codes.redeem(player, code);
	}

	@Override
	public CompletableFuture<Void> addObjectiveProgress(UUID player, String objective, long amount) {
		return quests.addProgress(player, objective, amount).thenApply(results -> null);
	}
}
