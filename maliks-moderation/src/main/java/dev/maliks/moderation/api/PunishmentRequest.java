package dev.maliks.moderation.api;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * A request to apply a punishment.
 *
 * @param type
 *            punishment type
 * @param target
 *            the punished player
 * @param targetName
 *            name the target had when the punishment was issued
 * @param actor
 *            staff member issuing it; the all-zero UUID for system actions
 * @param actorName
 *            display name of the actor
 * @param reason
 *            reason; may be blank, in which case the configured default is used
 * @param duration
 *            time until the punishment expires; {@code null} for permanent.
 *            Ignored for {@link PunishmentType#WARN} and
 *            {@link PunishmentType#KICK}, which are always permanent records.
 */
public record PunishmentRequest(PunishmentType type, UUID target, String targetName, UUID actor, String actorName,
		String reason, Duration duration) {

	public PunishmentRequest {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(targetName, "targetName");
		Objects.requireNonNull(actor, "actor");
		Objects.requireNonNull(actorName, "actorName");
	}
}
