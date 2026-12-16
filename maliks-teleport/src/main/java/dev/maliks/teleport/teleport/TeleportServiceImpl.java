package dev.maliks.teleport.teleport;

import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.Home;
import dev.maliks.teleport.api.SpawnPoint;
import dev.maliks.teleport.api.TeleportService;
import dev.maliks.teleport.api.Warp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;

/** Default {@link TeleportService} implementation. */
public final class TeleportServiceImpl implements TeleportService {

	private final MaliksTeleportPlugin plugin;

	public TeleportServiceImpl(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public CompletableFuture<List<Home>> homes(UUID player) {
		return plugin.repository().homes(player);
	}

	@Override
	public CompletableFuture<Optional<Home>> home(UUID player, String name) {
		return plugin.repository().home(player, name == null ? "" : name.toLowerCase(java.util.Locale.ROOT));
	}

	@Override
	public CompletableFuture<List<Warp>> warps() {
		return plugin.repository().warps();
	}

	@Override
	public CompletableFuture<Optional<Warp>> warp(String name) {
		return plugin.repository().warp(name == null ? "" : name.toLowerCase(java.util.Locale.ROOT));
	}

	@Override
	public CompletableFuture<Optional<SpawnPoint>> spawn(String world) {
		return plugin.repository().spawn(world);
	}

	@Override
	public CompletableFuture<Optional<SpawnPoint>> spawnFor(String world, String fallbackWorld) {
		return plugin.repository().spawnFor(world, fallbackWorld);
	}

	@Override
	public int homeLimit(Player player) {
		return plugin.homeLimit(player);
	}

	@Override
	public boolean isTeleporting(UUID player) {
		return plugin.warmup().isPending(player);
	}

	@Override
	public boolean cancelTeleport(UUID player) {
		return plugin.warmup().cancel(player);
	}

	@Override
	public CompletableFuture<Void> clearHomes(UUID player) {
		return plugin.repository().clearHomes(player);
	}
}
