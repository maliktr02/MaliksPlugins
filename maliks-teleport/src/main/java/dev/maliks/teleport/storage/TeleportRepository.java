package dev.maliks.teleport.storage;

import dev.maliks.api.MaliksStorage;
import dev.maliks.teleport.api.Home;
import dev.maliks.teleport.api.SpawnPoint;
import dev.maliks.teleport.api.Warp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to homes, warps and spawns. */
public final class TeleportRepository {

	private final MaliksStorage storage;

	public TeleportRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	public CompletableFuture<List<Home>> homes(UUID owner) {
		return storage.query("SELECT name, world, x, y, z, yaw, pitch FROM teleport_homes WHERE uuid = ? ORDER BY name",
				resultSet -> new Home(owner, resultSet.getString(1), resultSet.getString(2), resultSet.getDouble(3),
						resultSet.getDouble(4), resultSet.getDouble(5), resultSet.getFloat(6), resultSet.getFloat(7)),
				owner.toString());
	}

	public CompletableFuture<Optional<Home>> home(UUID owner, String name) {
		return storage.queryFirst(
				"SELECT name, world, x, y, z, yaw, pitch FROM teleport_homes WHERE uuid = ? AND name = ?",
				resultSet -> new Home(owner, resultSet.getString(1), resultSet.getString(2), resultSet.getDouble(3),
						resultSet.getDouble(4), resultSet.getDouble(5), resultSet.getFloat(6), resultSet.getFloat(7)),
				owner.toString(), name);
	}

	public CompletableFuture<Integer> countHomes(UUID owner) {
		return storage.queryFirst("SELECT COUNT(*) FROM teleport_homes WHERE uuid = ?",
				resultSet -> resultSet.getInt(1), owner.toString()).thenApply(count -> count.orElse(0));
	}

	/**
	 * Saves a home, enforcing the limit only when the home does not exist yet.
	 *
	 * @return true when the home was saved, false when the limit was reached
	 */
	public CompletableFuture<Boolean> saveHome(Home home, int limit) {
		long now = System.currentTimeMillis();
		return storage.transaction(executor -> {
			boolean exists = executor.queryFirst("SELECT 1 FROM teleport_homes WHERE uuid = ? AND name = ?",
					resultSet -> 1, home.owner().toString(), home.name()).isPresent();
			if (!exists) {
				int count = executor.queryFirst("SELECT COUNT(*) FROM teleport_homes WHERE uuid = ?",
						resultSet -> resultSet.getInt(1), home.owner().toString()).orElse(0);
				if (count >= limit) {
					return false;
				}
				executor.update(
						"INSERT INTO teleport_homes (uuid, name, world, x, y, z, yaw, pitch, created_at, updated_at)"
								+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
						home.owner().toString(), home.name(), home.world(), home.x(), home.y(), home.z(), home.yaw(),
						home.pitch(), now, now);
			} else {
				executor.update(
						"UPDATE teleport_homes SET world = ?, x = ?, y = ?, z = ?, yaw = ?, pitch = ?, updated_at = ?"
								+ " WHERE uuid = ? AND name = ?",
						home.world(), home.x(), home.y(), home.z(), home.yaw(), home.pitch(), now,
						home.owner().toString(), home.name());
			}
			return true;
		});
	}

	public CompletableFuture<Boolean> deleteHome(UUID owner, String name) {
		return storage.update("DELETE FROM teleport_homes WHERE uuid = ? AND name = ?", owner.toString(), name)
				.thenApply(affected -> affected > 0);
	}

	public CompletableFuture<Void> clearHomes(UUID owner) {
		return storage.update("DELETE FROM teleport_homes WHERE uuid = ?", owner.toString())
				.thenApply(affected -> null);
	}

	public CompletableFuture<List<Warp>> warps() {
		return storage.query("SELECT name, world, x, y, z, yaw, pitch, permission FROM teleport_warps ORDER BY name",
				TeleportRepository::mapWarp);
	}

	public CompletableFuture<Optional<Warp>> warp(String name) {
		return storage.queryFirst(
				"SELECT name, world, x, y, z, yaw, pitch, permission FROM teleport_warps WHERE name = ?",
				TeleportRepository::mapWarp, name);
	}

	public CompletableFuture<Void> saveWarp(Warp warp, String createdBy) {
		long now = System.currentTimeMillis();
		return storage.update(
				"UPDATE teleport_warps SET world = ?, x = ?, y = ?, z = ?, yaw = ?, pitch = ?,"
						+ " permission = ?, updated_at = ? WHERE name = ?",
				warp.world(), warp.x(), warp.y(), warp.z(), warp.yaw(), warp.pitch(), warp.permission(), now,
				warp.name()).thenCompose(updated -> {
					if (updated > 0) {
						return CompletableFuture.completedFuture(null);
					}
					return storage.update(
							"INSERT INTO teleport_warps (name, world, x, y, z, yaw, pitch, permission, created_by,"
									+ " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
							warp.name(), warp.world(), warp.x(), warp.y(), warp.z(), warp.yaw(), warp.pitch(),
							warp.permission(), createdBy == null ? "" : createdBy, now, now)
							.thenApply(affected -> null);
				});
	}

	public CompletableFuture<Boolean> deleteWarp(String name) {
		return storage.update("DELETE FROM teleport_warps WHERE name = ?", name).thenApply(affected -> affected > 0);
	}

	public CompletableFuture<Optional<SpawnPoint>> spawn(String world) {
		return storage.queryFirst("SELECT world, x, y, z, yaw, pitch FROM teleport_spawns WHERE world = ?",
				resultSet -> new SpawnPoint(resultSet.getString(1), resultSet.getDouble(2), resultSet.getDouble(3),
						resultSet.getDouble(4), resultSet.getFloat(5), resultSet.getFloat(6)),
				world);
	}

	/** Spawn of {@code world}, falling back to {@code fallbackWorld} when unset. */
	public CompletableFuture<Optional<SpawnPoint>> spawnFor(String world, String fallbackWorld) {
		return spawn(world).thenCompose(found -> {
			if (found.isPresent() || fallbackWorld == null || fallbackWorld.equals(world)) {
				return CompletableFuture.completedFuture(found);
			}
			return spawn(fallbackWorld);
		});
	}

	public CompletableFuture<Void> saveSpawn(SpawnPoint point, String updatedBy) {
		long now = System.currentTimeMillis();
		return storage.update(
				"UPDATE teleport_spawns SET x = ?, y = ?, z = ?, yaw = ?, pitch = ?, updated_by = ?, updated_at = ?"
						+ " WHERE world = ?",
				point.x(), point.y(), point.z(), point.yaw(), point.pitch(), updatedBy == null ? "" : updatedBy, now,
				point.world()).thenCompose(updated -> {
					if (updated > 0) {
						return CompletableFuture.completedFuture(null);
					}
					return storage
							.update("INSERT INTO teleport_spawns (world, x, y, z, yaw, pitch, updated_by, updated_at)"
									+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?)", point.world(), point.x(), point.y(),
									point.z(), point.yaw(), point.pitch(), updatedBy == null ? "" : updatedBy, now)
							.thenApply(affected -> null);
				});
	}

	private static Warp mapWarp(java.sql.ResultSet resultSet) throws java.sql.SQLException {
		String permission = resultSet.getString(8);
		return new Warp(resultSet.getString(1), resultSet.getString(2), resultSet.getDouble(3), resultSet.getDouble(4),
				resultSet.getDouble(5), resultSet.getFloat(6), resultSet.getFloat(7),
				permission == null ? "" : permission);
	}
}
