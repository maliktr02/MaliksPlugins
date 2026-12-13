package dev.maliks.moderation.command;

import dev.maliks.moderation.MaliksModerationPlugin;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

/** {@code /mod <reload>}. */
public final class ModCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public ModCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
			plugin.reload();
			plugin.messages().send(sender, "general.reloaded");
			return true;
		}
		plugin.messages().send(sender, "moderation.usage.mod");
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		return args.length == 1 ? List.of("reload") : List.of();
	}
}
