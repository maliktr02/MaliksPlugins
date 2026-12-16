package dev.maliks.teleport.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;

/**
 * Runtime view of MaliksTeleport.
 *
 * <pre>{@code
 * TeleportService teleport = api.services().find(TeleportService.class).orElse(null);
 * teleport.homes(uuid).thenAccept(homes -> ...);
 * }</pre>
 */
public interface TeleportService {

	/** All homes of a player, sorted by name. */
	CompletableFuture<List<Home>> homes(UUID player);

	/** One home of a player. */
	CompletableFuture<Optional<Home>> home(UUID player, String name);

	/** All warps, sorted by name. */
	CompletableFuture<List<Warp>> warps();

	/** One warp, or empty when it does not exist. */
	CompletableFuture<Optional<Warp>> warp(String name);

	/** The spawn of a world. */
	CompletableFuture<Optional<SpawnPoint>> spawn(String world);

	/**
	 * The spawn used by {@code /spawn} in the given world, with overworld fallback.
	 */
	CompletableFuture<Optional<SpawnPoint>> spawnFor(String world, String fallbackWorld);

	/** Effective home limit for a player, including numeric permission tiers. */
	int homeLimit(Player player);

	/** True while the player has a teleport warmup running. */
	boolean isTeleporting(UUID player);

	/** Cancels a running teleport warmup. Returns true when one was cancelled. */
	boolean cancelTeleport(UUID player);

	/** Deletes every home of a player. */
	CompletableFuture<Void> clearHomes(UUID player);
}
