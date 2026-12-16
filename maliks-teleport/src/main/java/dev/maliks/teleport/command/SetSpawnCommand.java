package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.SpawnPoint;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /setspawn} command. */
public final class SetSpawnCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public SetSpawnCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.setspawn")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		Location location = player.getLocation();
		String worldName = location.getWorld().getName();
		SpawnPoint spawn = new SpawnPoint(worldName, location.getX(), location.getY(), location.getZ(),
				location.getYaw(), location.getPitch());
		plugin.complete(plugin.repository().saveSpawn(spawn, player.getName()), player,
				ignored -> plugin.messages().send(player, "teleport.spawn.set", Placeholder.of("world", worldName)));
		return true;
	}
}
