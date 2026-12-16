package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.SpawnPoint;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /spawn} command. */
public final class SpawnCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public SpawnCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.spawn")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (!plugin.settings().spawn().enabled()) {
			plugin.messages().send(player, "teleport.spawn.disabled");
			return true;
		}
		World current = player.getWorld();
		World primary = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
		String fallback = primary == null || primary.equals(current) ? null : primary.getName();
		plugin.complete(plugin.repository().spawnFor(current.getName(), fallback), player, found -> {
			if (found.isEmpty()) {
				plugin.messages().send(player, "teleport.spawn.missing");
				return;
			}
			SpawnPoint spawn = found.get();
			Location location = plugin.location(player, spawn.world(), spawn.x(), spawn.y(), spawn.z(), spawn.yaw(),
					spawn.pitch());
			if (location != null) {
				plugin.teleport(player, location, "teleport.spawn.teleported");
			}
		});
		return true;
	}
}
