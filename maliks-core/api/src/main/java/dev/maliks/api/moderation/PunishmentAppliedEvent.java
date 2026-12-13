package dev.maliks.api.moderation;

import java.util.Objects;
import java.util.UUID;

/**
 * Event published after a punishment has been stored.
 *
 * <p>
 * The type is a plain string ({@code BAN}, {@code MUTE}, {@code WARN},
 * {@code KICK}) so this module stays free of moderation-specific types. The
 * event is delivered asynchronously.
 *
 * @param id
 *            database id of the punishment
 * @param type
 *            punishment type
 * @param target
 *            the punished player
 * @param targetName
 *            name the target had when the punishment was issued
 * @param actor
 *            the staff member who issued it; the all-zero UUID for system
 *            actions such as an automatic spam mute
 * @param actorName
 *            display name of the actor
 * @param reason
 *            reason shown to the player and stored in history
 * @param createdAt
 *            epoch millis
 * @param expiresAt
 *            epoch millis, or {@code null} for a permanent punishment
 */
public record PunishmentAppliedEvent(long id, String type, UUID target, String targetName, UUID actor, String actorName,
		String reason, long createdAt, Long expiresAt) {

	public PunishmentAppliedEvent {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(targetName, "targetName");
		Objects.requireNonNull(actor, "actor");
		Objects.requireNonNull(actorName, "actorName");
		Objects.requireNonNull(reason, "reason");
	}

	/** Is the punishment permanent? */
	public boolean permanent() {
		return expiresAt == null;
	}
}
