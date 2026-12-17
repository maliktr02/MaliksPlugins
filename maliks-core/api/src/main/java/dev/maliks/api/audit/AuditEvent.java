package dev.maliks.api.audit;

import java.util.Objects;
import java.util.UUID;

/**
 * A single immutable audit record.
 *
 * <p>
 * Events are created at the moment something happens and stored later, in
 * batches, by whoever implements {@link AuditService}. The text fields are
 * truncated to the widths MaliksAudit's tables use, so a producer can never
 * overflow storage with an oversized message.
 *
 * @param createdAt
 *            epoch millis of the moment the event happened
 * @param type
 *            event category; never {@code null}
 * @param action
 *            short verb describing what happened, e.g. {@code join} or
 *            {@code shop-buy}; never {@code null}
 * @param actorId
 *            player the event belongs to, or {@code null} for a purely
 *            server-side event
 * @param actorName
 *            name the actor had at that moment; {@code null} without an actor
 * @param world
 *            world name; {@code null} when the event has no location
 * @param x
 *            block x; {@code null} without a location
 * @param y
 *            block y; {@code null} without a location
 * @param z
 *            block z; {@code null} without a location
 * @param target
 *            what the event acted on (a player name, a container, an item); may
 *            be {@code null}
 * @param details
 *            free-form detail line; may be {@code null}
 */
public record AuditEvent(long createdAt, AuditType type, String action, UUID actorId, String actorName, String world,
		Integer x, Integer y, Integer z, String target, String details) {

	public AuditEvent {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(action, "action");
		action = limit(action, 64);
		actorName = limit(actorName, 16);
		world = limit(world, 64);
		target = limit(target, 64);
		details = limit(details, 512);
		if (actorId == null) {
			actorName = null;
		}
	}

	/** A server-side event without an actor or a location. */
	public static AuditEvent system(long createdAt, AuditType type, String action, String details) {
		return new AuditEvent(createdAt, type, action, null, null, null, null, null, null, null, details);
	}

	/** An event caused by a player, without a location. */
	public static AuditEvent player(long createdAt, AuditType type, String action, UUID actorId, String actorName,
			String details) {
		return new AuditEvent(createdAt, type, action, actorId, actorName, null, null, null, null, null, details);
	}

	/** Returns a copy that carries the given block location. */
	public AuditEvent at(String world, int x, int y, int z) {
		return new AuditEvent(createdAt, type, action, actorId, actorName, world, x, y, z, target, details);
	}

	/** Returns a copy that carries the given target. */
	public AuditEvent targeting(String target) {
		return new AuditEvent(createdAt, type, action, actorId, actorName, world, x, y, z, target, details);
	}

	private static String limit(String value, int max) {
		if (value == null || value.length() <= max) {
			return value;
		}
		return value.substring(0, max);
	}
}
