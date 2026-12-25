package dev.maliks.afk.command;

import dev.maliks.afk.MaliksAFKPlugin;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /afk} toggle and {@code /afk reload}. */
public final class AfkCommand implements CommandExecutor, TabCompleter {

	private final MaliksAFKPlugin plugin;

	public AfkCommand(MaliksAFKPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
			if (!sender.hasPermission("maliks.afk.admin")) {
				plugin.messages().send(sender, "afk.no-permission");
				return true;
			}
			plugin.reload();
			plugin.messages().send(sender, "afk.reloaded");
			return true;
		}
		if (args.length > 0) {
			plugin.messages().send(sender, "afk.usage");
			return true;
		}
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "afk.player-only");
			return true;
		}
		boolean away = plugin.toggle(player.getUniqueId());
		plugin.messages().send(player, away ? "afk.entered" : "afk.exited");
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length != 1 || !sender.hasPermission("maliks.afk.admin")) {
			return List.of();
		}
		return List.of("reload").stream().filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT)))
				.toList();
	}
}
