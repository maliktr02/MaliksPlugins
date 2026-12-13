package dev.maliks.moderation.punishment;

import dev.maliks.api.MaliksEvents;
import dev.maliks.api.MaliksStorage;
import dev.maliks.api.MaliksStorage.RowMapper;
import dev.maliks.api.moderation.PunishmentAppliedEvent;
import dev.maliks.api.moderation.PunishmentRevokedEvent;
import dev.maliks.moderation.api.Punishment;
import dev.maliks.moderation.api.PunishmentRequest;
import dev.maliks.moderation.api.PunishmentService;
import dev.maliks.moderation.api.PunishmentType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC-backed {@link PunishmentService}.
 *
 * <p>
 * Every state change is written in a single statement or transaction and then
 * published on the event bus. The mute cache is updated as part of the same
 * call, so the chat thread never has to wait for the database.
 */
public final class JdbcPunishmentService implements PunishmentService {

	private static final String COLUMNS = "id, type, target_uuid, target_name, actor_uuid, actor_name, reason, server,"
			+ " created_at, expires_at, revoked_by, revoked_by_name, revoked_at, revoke_reason";
	private static final String INSERT = "INSERT INTO mod_punishments (type, target_uuid, target_name, actor_uuid,"
			+ " actor_name, reason, server, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

	/** Maps a row of {@code mod_punishments}; also reused by tests. */
	public static final RowMapper<Punishment> MAPPER = JdbcPunishmentService::map;

	private final MaliksStorage storage;
	private final MaliksEvents events;
	private final String serverName;
	private final Logger logger;
	private final ConcurrentHashMap<UUID, Long> muteCache = new ConcurrentHashMap<>();

	public JdbcPunishmentService(MaliksStorage storage, MaliksEvents events, String serverName, Logger logger) {
		this.storage = Objects.requireNonNull(storage, "storage");
		this.events = Objects.requireNonNull(events, "events");
		this.serverName = Objects.requireNonNull(serverName, "serverName");
		this.logger = Objects.requireNonNull(logger, "logger");
	}

	@Override
	public CompletableFuture<Punishment> apply(PunishmentRequest request) {
		Objects.requireNonNull(request, "request");
		long now = System.currentTimeMillis();
		Long expiresAt = expiryOf(request, now);
		String reason = clamp(blankToDefault(request.reason()), 255);
		String targetName = clamp(request.targetName(), 64);
		String actorName = clamp(request.actorName(), 64);

		return storage.insert(INSERT, request.type(), request.target(), targetName, request.actor(), actorName, reason,
				clamp(serverName, 64), now, expiresAt).thenApply(id -> {
					Punishment punishment = new Punishment(id, request.type(), request.target(), targetName,
							request.actor(), actorName, reason, now, expiresAt, null, null, null, null,
							clamp(serverName, 64));
					if (punishment.type() == PunishmentType.MUTE && punishment.active(now)) {
						muteCache.put(punishment.target(), expiresAt == null ? Long.MAX_VALUE : expiresAt);
					}
					events.publish(new PunishmentAppliedEvent(punishment.id(), punishment.type().name(),
							punishment.target(), punishment.targetName(), punishment.actor(), punishment.actorName(),
							punishment.reason(), punishment.createdAt(), punishment.expiresAt()));
					return punishment;
				}).exceptionally(error -> {
					logger.log(Level.SEVERE, "Could not store the punishment for " + request.target(), error);
					throw new java.util.concurrent.CompletionException(error);
				});
	}

	@Override
	public CompletableFuture<Boolean> revoke(long id, UUID actor, String actorName, String reason) {
		Objects.requireNonNull(actor, "actor");
		String revokeReason = clamp(reason == null || reason.isBlank() ? "Revoked" : reason, 255);
		String revokedByName = clamp(actorName == null ? "" : actorName, 64);
		long now = System.currentTimeMillis();

		return storage.transaction(transaction -> {
			Optional<Punishment> found = transaction
					.queryFirst("SELECT " + COLUMNS + " FROM mod_punishments WHERE id = ?", MAPPER, id);
			if (found.isEmpty() || found.get().revoked()) {
				return Optional.<Punishment>empty();
			}
			int updated = transaction.update(
					"UPDATE mod_punishments SET revoked_by = ?, revoked_by_name = ?,"
							+ " revoked_at = ?, revoke_reason = ? WHERE id = ? AND revoked_at IS NULL",
					actor, revokedByName, now, revokeReason, id);
			return updated == 1 ? found : Optional.<Punishment>empty();
		}).thenApply(revoked -> {
			if (revoked.isEmpty()) {
				return Boolean.FALSE;
			}
			Punishment punishment = revoked.get();
			events.publish(new PunishmentRevokedEvent(punishment.id(), punishment.type().name(), punishment.target(),
					actor, revokedByName, revokeReason));
			if (punishment.type() == PunishmentType.MUTE) {
				muteCache.remove(punishment.target());
				refreshMute(punishment.target());
			}
			return Boolean.TRUE;
		}).exceptionally(error -> {
			logger.log(Level.SEVERE, "Could not revoke punishment " + id, error);
			return Boolean.FALSE;
		});
	}

	@Override
	public CompletableFuture<Optional<Punishment>> active(PunishmentType type, UUID target) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(target, "target");
		return storage.queryFirst(
				"SELECT " + COLUMNS + " FROM mod_punishments WHERE target_uuid = ? AND type = ?"
						+ " AND revoked_at IS NULL AND (expires_at IS NULL OR expires_at > ?)"
						+ " ORDER BY created_at DESC, id DESC LIMIT 1",
				MAPPER, target, type, System.currentTimeMillis());
	}

	@Override
	public CompletableFuture<Optional<Punishment>> activeBan(UUID target) {
		return active(PunishmentType.BAN, target);
	}

	@Override
	public CompletableFuture<Optional<Punishment>> activeMute(UUID target) {
		return active(PunishmentType.MUTE, target);
	}

	@Override
	public CompletableFuture<Optional<Punishment>> find(long id) {
		return storage.queryFirst("SELECT " + COLUMNS + " FROM mod_punishments WHERE id = ?", MAPPER, id);
	}

	@Override
	public CompletableFuture<List<Punishment>> history(UUID target, int limit) {
		Objects.requireNonNull(target, "target");
		return storage.query("SELECT " + COLUMNS + " FROM mod_punishments WHERE target_uuid = ?"
				+ " ORDER BY created_at DESC, id DESC LIMIT ?", MAPPER, target, Math.max(1, limit));
	}

	@Override
	public CompletableFuture<List<Punishment>> warnings(UUID target, int limit) {
		Objects.requireNonNull(target, "target");
		return storage.query(
				"SELECT " + COLUMNS + " FROM mod_punishments WHERE target_uuid = ? AND type = ?"
						+ " ORDER BY created_at DESC, id DESC LIMIT ?",
				MAPPER, target, PunishmentType.WARN, Math.max(1, limit));
	}

	@Override
	public CompletableFuture<Void> refreshMute(UUID target) {
		Objects.requireNonNull(target, "target");
		return activeMute(target).thenAccept(found -> {
			if (found.isPresent()) {
				Punishment mute = found.get();
				muteCache.put(target, mute.expiresAt() == null ? Long.MAX_VALUE : mute.expiresAt());
			} else {
				muteCache.remove(target);
			}
		}).exceptionally(error -> {
			logger.log(Level.WARNING, "Could not refresh the mute state of " + target, error);
			muteCache.remove(target);
			return null;
		});
	}

	@Override
	public boolean muted(UUID target) {
		Long expiry = muteCache.get(target);
		return expiry != null && expiry > System.currentTimeMillis();
	}

	@Override
	public Optional<Long> muteExpiresAt(UUID target) {
		Long expiry = muteCache.get(target);
		if (expiry == null || expiry <= System.currentTimeMillis()) {
			return Optional.empty();
		}
		return Optional.of(expiry);
	}

	@Override
	public void invalidateMute(UUID target) {
		muteCache.remove(target);
	}

	private static Long expiryOf(PunishmentRequest request, long now) {
		if (request.type() != PunishmentType.BAN && request.type() != PunishmentType.MUTE) {
			return null;
		}
		if (request.duration() == null) {
			return null;
		}
		if (request.duration().isZero() || request.duration().isNegative()) {
			throw new IllegalArgumentException("The duration of a punishment must be positive");
		}
		long millis;
		try {
			millis = request.duration().toMillis();
		} catch (ArithmeticException exception) {
			return Long.MAX_VALUE;
		}
		long expiresAt = now + millis;
		return expiresAt < now ? Long.MAX_VALUE : expiresAt;
	}

	private static String blankToDefault(String value) {
		return value == null || value.isBlank() ? "No reason given" : value;
	}

	private static String clamp(String value, int maxLength) {
		if (value == null) {
			return "";
		}
		return value.length() <= maxLength ? value : value.substring(0, maxLength);
	}

	private static Punishment map(ResultSet resultSet) throws SQLException {
		return new Punishment(resultSet.getLong("id"), PunishmentType.valueOf(resultSet.getString("type")),
				UUID.fromString(resultSet.getString("target_uuid")), resultSet.getString("target_name"),
				UUID.fromString(resultSet.getString("actor_uuid")), resultSet.getString("actor_name"),
				resultSet.getString("reason"), resultSet.getLong("created_at"), nullableLong(resultSet, "expires_at"),
				uuidOrNull(resultSet.getString("revoked_by")), resultSet.getString("revoked_by_name"),
				nullableLong(resultSet, "revoked_at"), resultSet.getString("revoke_reason"),
				resultSet.getString("server"));
	}

	private static Long nullableLong(ResultSet resultSet, String column) throws SQLException {
		long value = resultSet.getLong(column);
		return resultSet.wasNull() ? null : value;
	}

	private static UUID uuidOrNull(String value) {
		return value == null ? null : UUID.fromString(value);
	}
}
