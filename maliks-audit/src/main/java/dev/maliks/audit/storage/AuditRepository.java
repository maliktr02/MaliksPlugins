package dev.maliks.audit.storage;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.log.BlockChange;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the audit tables. */
public final class AuditRepository {

	private final MaliksStorage storage;

	public AuditRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Stores a batch of events inside one transaction. */
	public CompletableFuture<Void> insertEvents(Collection<AuditEvent> batch) {
		if (batch.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		List<AuditEvent> events = List.copyOf(batch);
		return storage.transaction(executor -> {
			for (AuditEvent event : events) {
				executor.update(
						"INSERT INTO audit_events (created_at, type, action, actor_uuid, actor_name,"
								+ " world, x, y, z, target, details) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
						event.createdAt(), event.type().key(), event.action(), string(event.actorId()),
						event.actorName(), event.world(), event.x(), event.y(), event.z(), event.target(),
						event.details());
			}
			return null;
		}).thenApply(ignored -> null);
	}

	/** Stores a batch of block changes inside one transaction. */
	public CompletableFuture<Void> insertBlocks(Collection<BlockChange> batch) {
		if (batch.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		List<BlockChange> changes = List.copyOf(batch);
		return storage.transaction(executor -> {
			for (BlockChange change : changes) {
				executor.update(
						"INSERT INTO block_history (created_at, actor_uuid, actor_name, world, x, y, z,"
								+ " action, material) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
						change.createdAt(), change.player().toString(), change.playerName(), change.world(), change.x(),
						change.y(), change.z(), change.action(), change.material());
			}
			return null;
		}).thenApply(ignored -> null);
	}

	/**
	 * Recent events of one player, newest first.
	 *
	 * @param actorName
	 *            exact player name to match
	 * @param actorUuid
	 *            the player's id when known; matches renamed players too
	 * @param types
	 *            type filter; an empty set means every type
	 */
	public CompletableFuture<List<AuditEvent>> events(String actorName, UUID actorUuid, Set<AuditType> types,
			int limit) {
		StringBuilder sql = new StringBuilder("SELECT created_at, type, action, actor_uuid, actor_name, world, x, y, z,"
				+ " target, details FROM audit_events WHERE (actor_name = ? OR actor_uuid = ?)");
		List<Object> params = new ArrayList<>();
		params.add(actorName);
		params.add(actorUuid != null ? actorUuid.toString() : actorName);
		if (!types.isEmpty()) {
			sql.append(" AND type IN (");
			for (AuditType type : types) {
				sql.append("?, ");
				params.add(type.key());
			}
			sql.setLength(sql.length() - 2);
			sql.append(')');
		}
		sql.append(" ORDER BY created_at DESC, id DESC LIMIT ?");
		params.add(limit);
		return storage.query(sql.toString(), AuditRepository::mapEvent, params.toArray());
	}

	/** Recent changes at one position, newest first. */
	public CompletableFuture<List<BlockChange>> blockHistory(String world, int x, int y, int z, int limit) {
		return storage.query(
				"SELECT created_at, actor_uuid, actor_name, world, x, y, z, action, material"
						+ " FROM block_history WHERE world = ? AND x = ? AND y = ? AND z = ?"
						+ " ORDER BY created_at DESC, id DESC LIMIT ?",
				AuditRepository::mapBlock, world, x, y, z, limit);
	}

	/** Deletes events older than the cutoff; returns the affected rows. */
	public CompletableFuture<Integer> purgeEvents(long beforeEpochMillis) {
		return storage.update("DELETE FROM audit_events WHERE created_at < ?", beforeEpochMillis);
	}

	/** Deletes block changes older than the cutoff; returns the affected rows. */
	public CompletableFuture<Integer> purgeBlocks(long beforeEpochMillis) {
		return storage.update("DELETE FROM block_history WHERE created_at < ?", beforeEpochMillis);
	}

	private static AuditEvent mapEvent(java.sql.ResultSet resultSet) throws java.sql.SQLException {
		return new AuditEvent(resultSet.getLong("created_at"), type(resultSet.getString("type")),
				resultSet.getString("action"), uuid(resultSet.getString("actor_uuid")),
				resultSet.getString("actor_name"), resultSet.getString("world"), integer(resultSet, "x"),
				integer(resultSet, "y"), integer(resultSet, "z"), resultSet.getString("target"),
				resultSet.getString("details"));
	}

	private static BlockChange mapBlock(java.sql.ResultSet resultSet) throws java.sql.SQLException {
		UUID player = UUID.fromString(resultSet.getString("actor_uuid"));
		return new BlockChange(resultSet.getLong("created_at"), player, resultSet.getString("actor_name"),
				resultSet.getString("world"), resultSet.getInt("x"), resultSet.getInt("y"), resultSet.getInt("z"),
				resultSet.getString("action"), resultSet.getString("material"));
	}

	private static AuditType type(String key) {
		AuditType type = AuditType.fromKey(key);
		return type == null ? AuditType.CUSTOM : type;
	}

	private static UUID uuid(String value) {
		return value == null || value.isBlank() ? null : UUID.fromString(value);
	}

	private static Integer integer(java.sql.ResultSet resultSet, String column) throws java.sql.SQLException {
		int value = resultSet.getInt(column);
		return resultSet.wasNull() ? null : value;
	}

	private static String string(UUID value) {
		return value == null ? null : value.toString();
	}
}
