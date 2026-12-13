package dev.maliks.moderation.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Moderation service. Every database method is asynchronous, so the main server
 * thread is never blocked.
 *
 * <p>
 * Other modules (for example an anti-cheat) should resolve this service from
 * the {@code MaliksServices} registry and apply punishments through it instead
 * of calling the database directly. That keeps caches and events consistent.
 */
public interface PunishmentService {

	/**
	 * Stores a new punishment and publishes {@code PunishmentAppliedEvent}.
	 *
	 * @return the stored punishment with its generated id
	 */
	CompletableFuture<Punishment> apply(PunishmentRequest request);

	/**
	 * Revokes a punishment by id. Revoking an already revoked punishment has no
	 * effect.
	 *
	 * @return {@code true} if this call performed the revocation
	 */
	CompletableFuture<Boolean> revoke(long id, UUID actor, String actorName, String reason);

	/** The punishment that currently applies, if any. */
	CompletableFuture<Optional<Punishment>> active(PunishmentType type, UUID target);

	/** Loads a single punishment by its database id. */
	CompletableFuture<Optional<Punishment>> find(long id);

	/** The ban that currently applies, if any. */
	CompletableFuture<Optional<Punishment>> activeBan(UUID target);

	/** The mute that currently applies, if any. */
	CompletableFuture<Optional<Punishment>> activeMute(UUID target);

	/** Punishment history, newest first. */
	CompletableFuture<List<Punishment>> history(UUID target, int limit);

	/** Warnings for a player, newest first. */
	CompletableFuture<List<Punishment>> warnings(UUID target, int limit);

	/** Loads the mute state into the cache (called on join). */
	CompletableFuture<Void> refreshMute(UUID target);

	/**
	 * Is the player muted? Reads only the local cache, so it is safe to call from
	 * the chat thread. The cache is primed on join and updated whenever a mute is
	 * applied or revoked.
	 */
	boolean muted(UUID target);

	/**
	 * Expiry of the cached mute in epoch millis, or empty when the player is not
	 * muted. {@link Long#MAX_VALUE} means the mute is permanent.
	 */
	Optional<Long> muteExpiresAt(UUID target);

	/** Drops the cached mute state. */
	void invalidateMute(UUID target);
}
