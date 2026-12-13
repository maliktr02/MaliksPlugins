package dev.maliks.api.moderation;

import java.util.Objects;
import java.util.UUID;

/**
 * A punishment as stored in the database.
 *
 * <p>
 * Instances are immutable snapshots. Use {@link #active(long)} to decide
 * whether the punishment currently applies, and compare against the current
 * time in epoch milliseconds.
 *
 * @param id
 *            database id
 * @param type
 *            punishment type
 * @param target
 *            the punished player
 * @param targetName
 *            name the target had when the punishment was issued
 * @param actor
 *            staff member who issued it; the all-zero UUID for system actions
 * @param actorName
 *            display name of the actor
 * @param reason
 *            stored reason
 * @param createdAt
 *            epoch millis
 * @param expiresAt
 *            epoch millis, or {@code null} for a permanent punishment
 * @param revokedBy
 *            staff member who revoked it, or {@code null}
 * @param revokedByName
 *            display name of the revoking staff member, or {@code null}
 * @param revokedAt
 *            epoch millis of the revocation, or {@code null}
 * @param revokeReason
 *            reason for the revocation, or {@code null}
 * @param server
 *            server that issued the punishment
 */
public record Punishment(long id, PunishmentType type, UUID target, String targetName, UUID actor, String actorName,
		String reason, long createdAt, Long expiresAt, UUID revokedBy, String revokedByName, Long revokedAt,
		String revokeReason, String server) {

	public Punishment {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(targetName, "targetName");
		Objects.requireNonNull(actor, "actor");
		Objects.requireNonNull(actorName, "actorName");
		Objects.requireNonNull(reason, "reason");
		Objects.requireNonNull(server, "server");
	}

	/** Is the punishment permanent (no expiry)? */
	public boolean permanent() {
		return expiresAt == null;
	}

	/** Has the punishment been revoked? */
	public boolean revoked() {
		return revokedAt != null;
	}

	/** Has the punishment expired at the given time? */
	public boolean expired(long now) {
		return expiresAt != null && expiresAt <= now;
	}

	/** Is the punishment neither revoked nor expired? */
	public boolean active(long now) {
		return !revoked() && !expired(now);
	}

	/** Remaining time in millis; zero for expired or revoked punishments. */
	public long remainingMillis(long now) {
		if (!active(now)) {
			return 0L;
		}
		return expiresAt == null ? Long.MAX_VALUE : expiresAt - now;
	}
}
