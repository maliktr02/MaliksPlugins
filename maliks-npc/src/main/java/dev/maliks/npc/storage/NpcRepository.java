package dev.maliks.npc.storage;

import dev.maliks.api.MaliksStorage;
import dev.maliks.npc.NpcAction;
import dev.maliks.npc.NpcDefinition;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the npc table. */
public final class NpcRepository {

	private final MaliksStorage storage;

	public NpcRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Every stored NPC, in id order. */
	public CompletableFuture<List<NpcDefinition>> loadAll() {
		return storage.query(
				"SELECT npc_id, name, skin, action, data, world, x, y, z, yaw FROM npc_npcs" + " ORDER BY npc_id",
				resultSet -> new NpcDefinition(resultSet.getString("npc_id"), resultSet.getString("name"),
						resultSet.getString("skin"), readAction(resultSet.getString("action")),
						resultSet.getString("data"), resultSet.getString("world"), resultSet.getDouble("x"),
						resultSet.getDouble("y"), resultSet.getDouble("z"), resultSet.getDouble("yaw")));
	}

	/** Inserts or fully overwrites one NPC. */
	public CompletableFuture<Void> upsert(NpcDefinition definition) {
		return storage.update(upsertSql(), definition.id(), definition.name(), definition.skin(),
				definition.action().name(), definition.data(), definition.world(), definition.x(), definition.y(),
				definition.z(), definition.yaw()).thenApply(ignored -> null);
	}

	/** Deletes one NPC; the returned number is the affected row count. */
	public CompletableFuture<Integer> delete(String id) {
		return storage.update("DELETE FROM npc_npcs WHERE npc_id = ?", id);
	}

	private String upsertSql() {
		return switch (storage.dialect()) {
			case "mysql" -> "INSERT INTO npc_npcs (npc_id, name, skin, action, data, world, x, y, z, yaw)"
					+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
					+ " ON DUPLICATE KEY UPDATE name = VALUES(name), skin = VALUES(skin),"
					+ " action = VALUES(action), data = VALUES(data), world = VALUES(world),"
					+ " x = VALUES(x), y = VALUES(y), z = VALUES(z), yaw = VALUES(yaw)";
			default -> "INSERT INTO npc_npcs (npc_id, name, skin, action, data, world, x, y, z, yaw)"
					+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
					+ " ON CONFLICT (npc_id) DO UPDATE SET name = excluded.name, skin = excluded.skin,"
					+ " action = excluded.action, data = excluded.data, world = excluded.world,"
					+ " x = excluded.x, y = excluded.y, z = excluded.z, yaw = excluded.yaw";
		};
	}

	private static NpcAction readAction(String value) {
		NpcAction action = NpcAction.parse(value);
		return action == null ? NpcAction.NONE : action;
	}
}
