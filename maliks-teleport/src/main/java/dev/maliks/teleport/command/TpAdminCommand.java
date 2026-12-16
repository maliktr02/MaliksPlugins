package dev.maliks.teleport.command;

import dev.maliks.teleport.MaliksTeleportPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** {@code /tpadmin reload} command. */
public final class TpAdminCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public TpAdminCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.teleport.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
			plugin.messages().send(sender, "general.usage", dev.maliks.api.Placeholder.of("usage", "/tpadmin reload"));
			return true;
		}
		plugin.reload();
		plugin.messages().send(sender, "general.reloaded");
		return true;
	}
}
