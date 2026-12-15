package dev.maliks.rewards.daily;

import dev.maliks.api.claim.ClaimResult;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.claim.ClaimStatus;
import dev.maliks.rewards.api.DailyClaimResult;
import dev.maliks.rewards.api.DailyClaimStatus;
import dev.maliks.rewards.api.DailyStatus;
import dev.maliks.rewards.config.DailyConfig;
import dev.maliks.rewards.config.Grant;
import dev.maliks.rewards.period.DayPeriod;
import dev.maliks.rewards.util.GrantSink;
import dev.maliks.rewards.util.PermissionTester;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Daily login rewards with streaks.
 *
 * <p>
 * The claim ledger guarantees a player is paid at most once per daily period;
 * the streak row is only updated by the request that inserted the claim.
 */
public final class DailyRewardService {

	private static final String REWARD_KEY = "daily";

	private final ClaimService claims;
	private final StreakStore streaks;
	private final DailyConfig config;
	private final DayPeriod periods;
	private final Clock clock;
	private final PermissionTester permissions;
	private final GrantSink sink;

	public DailyRewardService(ClaimService claims, StreakStore streaks, DailyConfig config, DayPeriod periods,
			Clock clock, PermissionTester permissions, GrantSink sink) {
		this.claims = Objects.requireNonNull(claims, "claims");
		this.streaks = Objects.requireNonNull(streaks, "streaks");
		this.config = Objects.requireNonNull(config, "config");
		this.periods = Objects.requireNonNull(periods, "periods");
		this.clock = Objects.requireNonNull(clock, "clock");
		this.permissions = permissions;
		this.sink = Objects.requireNonNull(sink, "sink");
	}

	public CompletableFuture<DailyStatus> status(UUID player) {
		Objects.requireNonNull(player, "player");
		Instant now = clock.instant();
		String periodKey = periods.dailyKey(now);
		CompletableFuture<Boolean> claimed = claims.isClaimed(player, REWARD_KEY, periodKey);
		CompletableFuture<StreakState> state = streaks.load(player);
		return claimed.thenCombine(state,
				(isClaimed, stored) -> new DailyStatus(stored == null ? 0 : stored.streak(), isClaimed, periodKey));
	}

	public CompletableFuture<DailyClaimResult> claim(UUID player) {
		Objects.requireNonNull(player, "player");
		if (!config.enabled()) {
			return CompletableFuture.completedFuture(new DailyClaimResult(DailyClaimStatus.DISABLED, 0));
		}
		if (!PermissionTester.allows(permissions, player, config.permission())) {
			return streaks.load(player).thenApply(
					state -> new DailyClaimResult(DailyClaimStatus.NO_PERMISSION, state == null ? 0 : state.streak()));
		}
		Instant now = clock.instant();
		String periodKey = periods.dailyKey(now);
		return claims.claim(player, REWARD_KEY, periodKey).thenCompose(result -> {
			if (result.status() == ClaimStatus.ALREADY_CLAIMED) {
				return streaks.load(player).thenApply(state -> new DailyClaimResult(DailyClaimStatus.ALREADY_CLAIMED,
						state == null ? 0 : state.streak()));
			}
			return streaks.load(player).thenCompose(state -> {
				int next = 1;
				if (state != null && state.lastPeriod().equals(periods.previousDailyKey(periodKey))) {
					next = state.streak() + 1;
				}
				int streak = next;
				return streaks.save(player, streak, periodKey, clock.millis()).thenApply(ignored -> {
					Grant grant = config.grantFor(streak);
					sink.grant(player, REWARD_KEY, grant,
							Map.of("streak", String.valueOf(streak), "period", periodKey));
					return new DailyClaimResult(DailyClaimStatus.CLAIMED, streak);
				});
			});
		});
	}

	/** Used by tests and diagnostics. */
	public String currentPeriodKey() {
		return periods.dailyKey(clock.instant());
	}
}
