package dev.maliks.api.claim;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Idempotent claim ledger shared by every module that hands something out once
 * per period.
 *
 * <p>
 * A claim is identified by {@code (player, rewardKey, periodKey)}. The database
 * enforces uniqueness, so two servers, a double click and a reconnect cannot
 * grant the same reward twice:
 *
 * <pre>{@code
 * ClaimResult result = claims.claim(playerId, "daily", "2026-12-15").join();
 * if (result.claimed()) {
 * 	grantReward(playerId);
 * }
 * }</pre>
 */
public interface ClaimService {

	/**
	 * Atomically records the claim. Never throws for a duplicate; inspect
	 * {@link ClaimResult#status()}.
	 *
	 * @throws IllegalArgumentException
	 *             if the key or period is blank or longer than the schema allows
	 */
	CompletableFuture<ClaimResult> claim(UUID player, String rewardKey, String periodKey);

	CompletableFuture<Boolean> isClaimed(UUID player, String rewardKey, String periodKey);

	/** Most recent claims for a player, newest first. */
	CompletableFuture<List<ClaimRecord>> history(UUID player, int limit);

	/** Removes one claim. Returns {@code true} when a row was deleted. */
	CompletableFuture<Boolean> revoke(UUID player, String rewardKey, String periodKey);

	/** Removes every claim a player has for a reward key. */
	CompletableFuture<Integer> revokeAll(UUID player, String rewardKey);
}
