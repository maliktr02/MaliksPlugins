package dev.maliks.kits.api;

import java.util.Objects;

/**
 * Result of {@link KitService#claim(java.util.UUID, String)}.
 *
 * @param status
 *            what happened
 * @param kitId
 *            normalized kit id
 * @param remainingMillis
 *            remaining cooldown when {@code status == ON_COOLDOWN}
 * @param cooldownMillis
 *            effective cooldown used for this claim
 */
public record KitClaimResult(KitClaimStatus status, String kitId, long remainingMillis, long cooldownMillis) {

	public KitClaimResult {
		Objects.requireNonNull(status, "status");
		Objects.requireNonNull(kitId, "kitId");
	}

	public boolean claimed() {
		return status == KitClaimStatus.CLAIMED;
	}
}
