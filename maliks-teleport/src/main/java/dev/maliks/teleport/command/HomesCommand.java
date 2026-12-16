package dev.maliks.teleport.command;

import dev.maliks.teleport.MaliksTeleportPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /homes} command. */
public final class HomesCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public HomesCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.homes")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		plugin.homesMenu().open(player);
		return true;
	}
}
