package dev.maliks.api.claim;

import java.util.Objects;
import java.util.UUID;

/**
 * One stored claim row.
 *
 * @param player
 *            player who made the claim
 * @param rewardKey
 *            identifier of the reward, e.g. {@code daily} or
 *            {@code quest:miner}
 * @param periodKey
 *            identifier of the period, e.g. {@code 2026-12-15} or {@code once}
 * @param claimedAt
 *            epoch millis
 */
public record ClaimRecord(UUID player, String rewardKey, String periodKey, long claimedAt) {

	public ClaimRecord {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(rewardKey, "rewardKey");
		Objects.requireNonNull(periodKey, "periodKey");
	}
}
