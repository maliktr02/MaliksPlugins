package dev.maliks.kits.api;

import java.util.Objects;

/**
 * Claim state of one kit for one player.
 *
 * @param kitId
 *            kit identifier
 * @param oneTime
 *            whether the kit is a one-time kit
 * @param claimed
 *            for one-time kits: whether the player already claimed it
 * @param remainingMillis
 *            remaining cooldown in milliseconds; 0 when ready
 */
public record KitStatus(String kitId, boolean oneTime, boolean claimed, long remainingMillis) {

	public KitStatus {
		Objects.requireNonNull(kitId, "kitId");
	}

	/** True when the player can claim the kit right now (permissions aside). */
	public boolean ready() {
		return !claimed && remainingMillis <= 0L;
	}
}
