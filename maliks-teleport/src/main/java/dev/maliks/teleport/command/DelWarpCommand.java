package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /delwarp <name>} command. */
public final class DelWarpCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public DelWarpCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.delwarp")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length != 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/delwarp <name>"));
			return true;
		}
		String name = args[0].trim().toLowerCase(Locale.ROOT);
		plugin.complete(plugin.repository().deleteWarp(name), player, deleted -> {
			if (Boolean.TRUE.equals(deleted)) {
				plugin.messages().send(player, "teleport.warp.deleted", Placeholder.of("name", name));
			} else {
				plugin.messages().send(player, "teleport.warp.missing", Placeholder.of("name", name));
			}
		});
		return true;
	}
}
