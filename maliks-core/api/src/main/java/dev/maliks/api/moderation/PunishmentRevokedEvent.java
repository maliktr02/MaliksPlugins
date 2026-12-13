package dev.maliks.api.moderation;

import java.util.Objects;
import java.util.UUID;

/**
 * Event published after a punishment has been revoked.
 *
 * <p>
 * A punishment can be revoked only once; a repeated revoke publishes nothing.
 * The event is delivered asynchronously.
 *
 * @param id
 *            database id of the punishment
 * @param type
 *            punishment type
 * @param target
 *            the affected player
 * @param actor
 *            the staff member who revoked it
 * @param actorName
 *            display name of the actor
 * @param reason
 *            reason for the revocation
 */
public record PunishmentRevokedEvent(long id, String type, UUID target, UUID actor, String actorName, String reason) {

	public PunishmentRevokedEvent {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(actor, "actor");
		Objects.requireNonNull(actorName, "actorName");
		Objects.requireNonNull(reason, "reason");
	}
}
