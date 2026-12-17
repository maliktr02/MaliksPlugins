package dev.maliks.scoreboard.command;

import dev.maliks.api.Placeholder;
import dev.maliks.scoreboard.MaliksScoreboardPlugin;
import dev.maliks.scoreboard.config.ScoreboardSettings.Line;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /scoreboard <toggle|slots|reload>}. */
public final class ScoreboardCommand implements CommandExecutor, TabCompleter {

	private final MaliksScoreboardPlugin plugin;

	public ScoreboardCommand(MaliksScoreboardPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		String action = args.length == 0 ? "toggle" : args[0].toLowerCase(Locale.ROOT);
		return switch (action) {
			case "toggle" -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "scoreboard.player-only");
					yield true;
				}
				if (!plugin.settings().enabled() || !plugin.sidebar().toggle(player)) {
					plugin.messages().send(sender, "scoreboard.disabled");
					yield true;
				}
				plugin.messages().send(sender,
						plugin.sidebar().isVisible(player) ? "scoreboard.shown" : "scoreboard.hidden");
				yield true;
			}
			case "slots" -> {
				List<Line> layout = sender instanceof Player player
						? plugin.settings().layoutFor(groupOf(player))
						: plugin.settings().defaultLayout();
				plugin.messages().send(sender, "scoreboard.slots",
						Placeholder.of("layout", sender instanceof Player ? groupOf((Player) sender) : "default"),
						Placeholder.of("lines", Integer.toString(layout.size())),
						Placeholder.of("ticks", Long.toString(plugin.settings().refreshTicks())));
				yield true;
			}
			case "reload" -> {
				if (!sender.hasPermission("maliks.scoreboard.admin")) {
					plugin.messages().send(sender, "scoreboard.usage");
					yield true;
				}
				plugin.reload();
				plugin.messages().send(sender, "scoreboard.reloaded");
				yield true;
			}
			default -> {
				plugin.messages().send(sender, "scoreboard.usage");
				yield true;
			}
		};
	}

	private String groupOf(Player player) {
		return plugin.perms() == null ? "default" : plugin.perms().primaryGroup(player.getUniqueId());
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length != 1) {
			return List.of();
		}
		String prefix = args[0].toLowerCase(Locale.ROOT);
		List<String> options = new java.util.ArrayList<>(List.of("toggle", "slots"));
		if (sender.hasPermission("maliks.scoreboard.admin")) {
			options.add("reload");
		}
		return options.stream().filter(option -> option.startsWith(prefix)).sorted().toList();
	}
}
