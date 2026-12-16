package dev.maliks.perms.engine;

import dev.maliks.api.MaliksStorage;
import dev.maliks.perms.importer.ImportData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * All SQL used by MaliksPerms.
 *
 * <p>
 * The class is Paper-free; it only depends on {@link MaliksStorage}, which
 * keeps it testable against SQLite.
 */
public final class PermsRepository {

	private static final String HOLDER_GROUP = "group";
	private static final String HOLDER_USER = "user";

	private final MaliksStorage storage;

	public PermsRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	// ------------------------------------------------------------------
	// Loading
	// ------------------------------------------------------------------

	public CompletableFuture<PermsSnapshot> loadSnapshot() {
		CompletableFuture<List<GroupRow>> groupsFuture = storage.query(
				"SELECT name, display_name, weight, prefix, suffix FROM perms_groups",
				rs -> new GroupRow(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5)));
		CompletableFuture<List<String[]>> inheritanceFuture = storage.query(
				"SELECT group_name, parent_name FROM perms_inheritance",
				rs -> new String[]{rs.getString(1), rs.getString(2)});
		CompletableFuture<List<NodeRow>> groupNodesFuture = storage.query(
				"SELECT holder_id, node, value, context, expires_at FROM perms_nodes WHERE holder_type = ?",
				PermsRepository::mapNodeRow, HOLDER_GROUP);
		CompletableFuture<List<NodeRow>> userNodesFuture = storage.query(
				"SELECT holder_id, node, value, context, expires_at FROM perms_nodes WHERE holder_type = ?",
				PermsRepository::mapNodeRow, HOLDER_USER);
		CompletableFuture<List<PlayerRow>> playersFuture = storage.query(
				"SELECT uuid, username, primary_group FROM perms_players",
				rs -> new PlayerRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3)));
		CompletableFuture<List<String[]>> userGroupsFuture = storage.query(
				"SELECT uuid, group_name FROM perms_user_groups", rs -> new String[]{rs.getString(1), rs.getString(2)});
		CompletableFuture<List<String>> tracksFuture = storage.query("SELECT name FROM perms_tracks",
				rs -> normalize(rs.getString(1)));
		CompletableFuture<List<TrackGroupRow>> trackGroupsFuture = storage.query(
				"SELECT track_name, group_name FROM perms_track_groups ORDER BY track_name, position",
				rs -> new TrackGroupRow(normalize(rs.getString(1)), normalize(rs.getString(2))));

		CompletableFuture<Void> all = CompletableFuture.allOf(groupsFuture, inheritanceFuture, groupNodesFuture,
				userNodesFuture, playersFuture, userGroupsFuture, tracksFuture, trackGroupsFuture);
		return all.thenApply(ignored -> {
			Map<String, MutableGroup> groups = new LinkedHashMap<>();
			for (GroupRow row : groupsFuture.join()) {
				String name = normalize(row.name());
				groups.put(name, new MutableGroup(name, row.displayName() == null ? name : row.displayName(),
						row.weight(), row.prefix(), row.suffix()));
			}
			for (String[] pair : inheritanceFuture.join()) {
				MutableGroup group = groups.get(normalize(pair[0]));
				if (group != null) {
					group.parents.add(normalize(pair[1]));
				}
			}
			for (NodeRow row : groupNodesFuture.join()) {
				MutableGroup group = groups.get(normalize(row.holderId()));
				if (group != null) {
					group.nodes.add(row.toNode());
				}
			}

			Map<UUID, MutableUser> users = new LinkedHashMap<>();
			for (PlayerRow row : playersFuture.join()) {
				String primary = row.primaryGroup() == null ? null : normalize(row.primaryGroup());
				users.put(row.uuid(),
						new MutableUser(row.uuid(), row.username() == null ? "" : row.username(), primary));
			}
			for (String[] pair : userGroupsFuture.join()) {
				UUID uuid;
				try {
					uuid = UUID.fromString(pair[0]);
				} catch (IllegalArgumentException exception) {
					continue;
				}
				users.computeIfAbsent(uuid, id -> new MutableUser(id, "", null)).groups.add(normalize(pair[1]));
			}
			for (NodeRow row : userNodesFuture.join()) {
				UUID uuid;
				try {
					uuid = UUID.fromString(row.holderId());
				} catch (IllegalArgumentException exception) {
					continue;
				}
				users.computeIfAbsent(uuid, id -> new MutableUser(id, "", null)).nodes.add(row.toNode());
			}

			Map<String, GroupEntry> groupEntries = new LinkedHashMap<>();
			for (MutableGroup group : groups.values()) {
				groupEntries.put(group.name, group.build());
			}
			Map<UUID, UserEntry> userEntries = new LinkedHashMap<>();
			for (MutableUser user : users.values()) {
				userEntries.put(user.uuid, user.build());
			}

			Map<String, List<String>> trackGroups = new LinkedHashMap<>();
			for (String track : tracksFuture.join()) {
				trackGroups.computeIfAbsent(track, key -> new ArrayList<>());
			}
			for (TrackGroupRow row : trackGroupsFuture.join()) {
				trackGroups.computeIfAbsent(row.track(), key -> new ArrayList<>()).add(row.group());
			}
			Map<String, TrackEntry> tracks = new LinkedHashMap<>();
			for (Map.Entry<String, List<String>> entry : trackGroups.entrySet()) {
				tracks.put(entry.getKey(), new TrackEntry(entry.getKey(), entry.getValue()));
			}
			return new PermsSnapshot(groupEntries, userEntries, tracks);
		});
	}

	public CompletableFuture<Long> version() {
		return storage.queryFirst("SELECT version FROM perms_version WHERE scope = 'global'", rs -> rs.getLong(1))
				.thenApply(found -> found.orElse(0L));
	}

	public CompletableFuture<Long> bumpVersion(long now) {
		return storage
				.update("UPDATE perms_version SET version = version + 1, updated_at = ? WHERE scope = 'global'", now)
				.thenCompose(rows -> {
					if (rows > 0) {
						return version();
					}
					return storage
							.update("INSERT INTO perms_version (scope, version, updated_at) VALUES ('global', 1, ?)",
									now)
							.thenCompose(inserted -> version());
				});
	}

	// ------------------------------------------------------------------
	// Groups
	// ------------------------------------------------------------------

	public CompletableFuture<Void> insertGroup(String name, String displayName) {
		return storage.update(
				"INSERT INTO perms_groups (name, display_name, weight, prefix, suffix) VALUES (?, ?, 0, NULL, NULL)",
				name, displayName).thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteGroup(String name) {
		List<CompletableFuture<?>> futures = List.of(storage.update("DELETE FROM perms_groups WHERE name = ?", name),
				storage.update("DELETE FROM perms_inheritance WHERE group_name = ? OR parent_name = ?", name, name),
				storage.update("DELETE FROM perms_nodes WHERE holder_type = ? AND holder_id = ?", HOLDER_GROUP, name),
				storage.update("DELETE FROM perms_user_groups WHERE group_name = ?", name),
				storage.update("DELETE FROM perms_track_groups WHERE group_name = ?", name));
		return allOf(futures);
	}

	public CompletableFuture<Void> updateGroupWeight(String name, int weight) {
		return storage.update("UPDATE perms_groups SET weight = ? WHERE name = ?", weight, name)
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> updateGroupPrefix(String name, String prefix) {
		return storage.update("UPDATE perms_groups SET prefix = ? WHERE name = ?", prefix, name)
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> updateGroupSuffix(String name, String suffix) {
		return storage.update("UPDATE perms_groups SET suffix = ? WHERE name = ?", suffix, name)
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> insertInheritance(String group, String parent) {
		return storage.update("INSERT INTO perms_inheritance (group_name, parent_name) VALUES (?, ?)", group, parent)
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteInheritance(String group, String parent) {
		return storage.update("DELETE FROM perms_inheritance WHERE group_name = ? AND parent_name = ?", group, parent)
				.thenApply(rows -> null);
	}

	// ------------------------------------------------------------------
	// Nodes
	// ------------------------------------------------------------------

	public CompletableFuture<Void> upsertNode(String holderType, String holderId, StoredNode node) {
		String context = node.contextString();
		String sql;
		if (isMysql()) {
			sql = "INSERT INTO perms_nodes (holder_type, holder_id, node, value, context, expires_at) "
					+ "VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE value = VALUES(value), "
					+ "expires_at = VALUES(expires_at)";
		} else {
			sql = "INSERT INTO perms_nodes (holder_type, holder_id, node, value, context, expires_at) "
					+ "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (holder_type, holder_id, node, context) "
					+ "DO UPDATE SET value = excluded.value, expires_at = excluded.expires_at";
		}
		return storage.update(sql, holderType, holderId, node.key(), node.value(), context, node.expiresAt())
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteNode(String holderType, String holderId, String node, String context) {
		return storage
				.update("DELETE FROM perms_nodes WHERE holder_type = ? AND holder_id = ? AND node = ? AND context = ?",
						holderType, holderId, node, context)
				.thenApply(rows -> null);
	}

	// ------------------------------------------------------------------
	// Users
	// ------------------------------------------------------------------

	public CompletableFuture<Void> ensurePlayer(UUID uuid, String username, long now) {
		String name = username == null || username.isBlank() ? uuid.toString().substring(0, 8) : username;
		String sql;
		if (isMysql()) {
			sql = "INSERT INTO perms_players (uuid, username, primary_group, updated_at) VALUES (?, ?, NULL, ?) "
					+ "ON DUPLICATE KEY UPDATE username = VALUES(username), updated_at = VALUES(updated_at)";
		} else {
			sql = "INSERT INTO perms_players (uuid, username, primary_group, updated_at) VALUES (?, ?, NULL, ?) "
					+ "ON CONFLICT (uuid) DO UPDATE SET username = excluded.username, updated_at = excluded.updated_at";
		}
		return storage.update(sql, uuid, name, now).thenApply(rows -> null);
	}

	public CompletableFuture<Void> insertUserGroup(UUID uuid, String group) {
		String sql = isMysql()
				? "INSERT IGNORE INTO perms_user_groups (uuid, group_name) VALUES (?, ?)"
				: "INSERT INTO perms_user_groups (uuid, group_name) VALUES (?, ?) ON CONFLICT DO NOTHING";
		return storage.update(sql, uuid, group).thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteUserGroup(UUID uuid, String group) {
		return storage.update("DELETE FROM perms_user_groups WHERE uuid = ? AND group_name = ?", uuid, group)
				.thenApply(rows -> null);
	}

	public CompletableFuture<Void> setPrimaryGroup(UUID uuid, String group) {
		return storage.update("UPDATE perms_players SET primary_group = ? WHERE uuid = ?", group, uuid)
				.thenApply(rows -> null);
	}

	// ------------------------------------------------------------------
	// Tracks
	// ------------------------------------------------------------------

	public CompletableFuture<Void> insertTrack(String name) {
		return storage.update("INSERT INTO perms_tracks (name) VALUES (?)", name).thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteTrack(String name) {
		List<CompletableFuture<?>> futures = List.of(storage.update("DELETE FROM perms_tracks WHERE name = ?", name),
				storage.update("DELETE FROM perms_track_groups WHERE track_name = ?", name));
		return allOf(futures);
	}

	public CompletableFuture<Void> insertTrackGroup(String track, String group, int position) {
		return storage.update("INSERT INTO perms_track_groups (track_name, group_name, position) VALUES (?, ?, ?)",
				track, group, position).thenApply(rows -> null);
	}

	public CompletableFuture<Void> deleteTrackGroup(String track, String group) {
		return storage.update("DELETE FROM perms_track_groups WHERE track_name = ? AND group_name = ?", track, group)
				.thenApply(rows -> null);
	}

	// ------------------------------------------------------------------
	// Bulk import
	// ------------------------------------------------------------------

	public CompletableFuture<Void> replaceAll(ImportData data, long now) {
		List<CompletableFuture<?>> deletes = List.of(storage.update("DELETE FROM perms_nodes"),
				storage.update("DELETE FROM perms_user_groups"), storage.update("DELETE FROM perms_inheritance"),
				storage.update("DELETE FROM perms_track_groups"), storage.update("DELETE FROM perms_tracks"),
				storage.update("DELETE FROM perms_groups"), storage.update("DELETE FROM perms_players"));
		return allOf(deletes).thenCompose(ignored -> {
			List<CompletableFuture<?>> writes = new ArrayList<>();
			for (ImportData.ImportedGroup group : data.groups()) {
				String name = normalize(group.name());
				if (name.isEmpty()) {
					continue;
				}
				writes.add(storage.update(
						"INSERT INTO perms_groups (name, display_name, weight, prefix, suffix) VALUES (?, ?, ?, ?, ?)",
						name, group.displayName() == null ? name : group.displayName(), group.weight(), group.prefix(),
						group.suffix()));
				for (String parent : group.parents()) {
					String normalizedParent = normalize(parent);
					if (!normalizedParent.isEmpty()) {
						writes.add(
								storage.update("INSERT INTO perms_inheritance (group_name, parent_name) VALUES (?, ?)",
										name, normalizedParent));
					}
				}
				for (StoredNode node : group.nodes()) {
					writes.add(upsertNode(HOLDER_GROUP, name, node));
				}
			}
			for (ImportData.ImportedUser user : data.users()) {
				writes.add(storage.update(
						"INSERT INTO perms_players (uuid, username, primary_group, updated_at) VALUES (?, ?, ?, ?) "
								+ (isMysql()
										? "ON DUPLICATE KEY UPDATE username = VALUES(username), primary_group = VALUES(primary_group), updated_at = VALUES(updated_at)"
										: "ON CONFLICT (uuid) DO UPDATE SET username = excluded.username, primary_group = excluded.primary_group, updated_at = excluded.updated_at"),
						user.uuid(), user.username() == null ? "" : user.username(),
						user.primaryGroup() == null ? null : normalize(user.primaryGroup()), now));
				for (String group : user.groups()) {
					String normalizedGroup = normalize(group);
					if (!normalizedGroup.isEmpty()) {
						writes.add(storage.update(isMysql()
								? "INSERT IGNORE INTO perms_user_groups (uuid, group_name) VALUES (?, ?)"
								: "INSERT INTO perms_user_groups (uuid, group_name) VALUES (?, ?) ON CONFLICT DO NOTHING",
								user.uuid(), normalizedGroup));
					}
				}
				for (StoredNode node : user.nodes()) {
					writes.add(upsertNode(HOLDER_USER, user.uuid().toString(), node));
				}
			}
			return allOf(writes);
		});
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	private boolean isMysql() {
		return "mysql".equalsIgnoreCase(storage.dialect());
	}

	private static CompletableFuture<Void> allOf(List<CompletableFuture<?>> futures) {
		return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
	}

	private static NodeRow mapNodeRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new NodeRow(rs.getString(1), rs.getString(2), rs.getBoolean(3), rs.getString(4), rs.getLong(5));
	}

	private static String normalize(String raw) {
		return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
	}

	private record GroupRow(String name, String displayName, int weight, String prefix, String suffix) {
	}

	private record NodeRow(String holderId, String key, boolean value, String context, long expiresAt) {

		StoredNode toNode() {
			return new StoredNode(key, value, StoredNode.ContextCodec.decode(context), expiresAt);
		}
	}

	private record PlayerRow(UUID uuid, String username, String primaryGroup) {
	}

	private record TrackGroupRow(String track, String group) {
	}

	private static final class MutableGroup {

		private final String name;
		private final String displayName;
		private final int weight;
		private final String prefix;
		private final String suffix;
		private final Set<String> parents = new LinkedHashSet<>();
		private final List<StoredNode> nodes = new ArrayList<>();

		private MutableGroup(String name, String displayName, int weight, String prefix, String suffix) {
			this.name = name;
			this.displayName = displayName;
			this.weight = weight;
			this.prefix = prefix;
			this.suffix = suffix;
		}

		private GroupEntry build() {
			return new GroupEntry(name, displayName, weight, prefix, suffix, parents, nodes);
		}
	}

	private static final class MutableUser {

		private final UUID uuid;
		private final String username;
		private final String primaryGroup;
		private final Set<String> groups = new LinkedHashSet<>();
		private final List<StoredNode> nodes = new ArrayList<>();

		private MutableUser(UUID uuid, String username, String primaryGroup) {
			this.uuid = uuid;
			this.username = username;
			this.primaryGroup = primaryGroup;
		}

		private UserEntry build() {
			return new UserEntry(uuid, username, primaryGroup, groups, nodes);
		}
	}
}
