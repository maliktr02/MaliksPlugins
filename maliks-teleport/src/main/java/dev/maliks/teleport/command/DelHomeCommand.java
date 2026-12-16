package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /delhome <name>} command. */
public final class DelHomeCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public DelHomeCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.delhome")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length != 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/delhome <name>"));
			return true;
		}
		String name = args[0].trim().toLowerCase(Locale.ROOT);
		plugin.complete(plugin.repository().deleteHome(player.getUniqueId(), name), player, deleted -> {
			if (Boolean.TRUE.equals(deleted)) {
				plugin.messages().send(player, "teleport.home.deleted", Placeholder.of("name", name));
			} else {
				plugin.messages().send(player, "teleport.home.missing", Placeholder.of("name", name));
			}
		});
		return true;
	}
}
