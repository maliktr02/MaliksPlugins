package dev.maliks.api.claim;

import java.util.Objects;

/**
 * Result of {@link ClaimService#claim(java.util.UUID, String, String)}.
 *
 * @param status
 *            whether the claim was newly created or already existed
 * @param claimedAt
 *            epoch millis of the claim (the original timestamp when already
 *            claimed)
 */
public record ClaimResult(ClaimStatus status, long claimedAt) {

	public ClaimResult {
		Objects.requireNonNull(status, "status");
	}

	/** Convenience shortcut for {@code status == ClaimStatus.CLAIMED}. */
	public boolean claimed() {
		return status == ClaimStatus.CLAIMED;
	}
}
