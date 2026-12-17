package dev.maliks.tab.command;

import dev.maliks.tab.MaliksTabPlugin;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * {@code /tab reload}: reloads configuration and messages and refreshes every
 * player's tab instantly.
 */
public final class TabCommand implements CommandExecutor, TabCompleter {

	private final MaliksTabPlugin plugin;

	public TabCommand(MaliksTabPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 1 && args[0].toLowerCase(Locale.ROOT).equals("reload")) {
			plugin.reload();
			plugin.api().messages().send(sender, "tab.reloaded");
			return true;
		}
		plugin.api().messages().send(sender, "tab.usage");
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1 && "reload".startsWith(args[0].toLowerCase(Locale.ROOT))) {
			return List.of("reload");
		}
		return List.of();
	}
}
