package dev.maliks.stats;

import dev.maliks.api.Placeholder;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/** {@code /statsadmin reload|wipe|counters}. */
public final class StatsAdminCommand implements CommandExecutor, TabCompleter {

	private final MaliksStatsPlugin plugin;

	public StatsAdminCommand(MaliksStatsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "stats.admin-usage");
			return true;
		}
		return switch (args[0].toLowerCase(Locale.ROOT)) {
			case "reload" -> {
				plugin.reload();
				plugin.messages().send(sender, "stats.reloaded");
				yield true;
			}
			case "counters" -> {
				plugin.engine().distinctCounters(200).thenAccept(counters -> plugin.api().scheduler().runSync(() -> {
					if (counters.isEmpty()) {
						plugin.messages().send(sender, "stats.no-counters");
						return;
					}
					plugin.messages().send(sender, "stats.counters-list", Placeholder.of("count", counters.size()));
					for (String counter : counters) {
						plugin.messages().send(sender, "stats.counter-entry", Placeholder.of("counter", counter));
					}
				}));
				yield true;
			}
			case "wipe" -> {
				if (args.length < 2) {
					plugin.messages().send(sender, "stats.admin-usage");
					yield true;
				}
				wipe(sender, args);
				yield true;
			}
			default -> {
				plugin.messages().send(sender, "stats.admin-usage");
				yield true;
			}
		};
	}

	private void wipe(CommandSender sender, String[] args) {
		OfflinePlayer target;
		try {
			target = Bukkit.getOfflinePlayer(args[1]);
		} catch (RuntimeException ignored) {
			plugin.messages().send(sender, "stats.unknown-player", Placeholder.of("player", args[1]));
			return;
		}
		if (!target.hasPlayedBefore() && !target.isOnline()) {
			plugin.messages().send(sender, "stats.unknown-player", Placeholder.of("player", args[1]));
			return;
		}
		String counter = args.length >= 3 && !args[2].equalsIgnoreCase("all")
				? StatsCommand.normalizeCounter(args[2])
				: null;
		plugin.engine().wipe(target.getUniqueId(), counter)
				.thenAccept(deleted -> plugin.api().scheduler().runSync(() -> plugin.messages().send(sender,
						"stats.wiped", Placeholder.of("player", StatsCommand.displayName(target.getUniqueId())),
						Placeholder.of("scope", counter == null ? "all" : counter), Placeholder.of("rows", deleted))));
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			return List.of("reload", "wipe", "counters").stream()
					.filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("wipe")) {
			return Bukkit.getOnlinePlayers().stream().map(org.bukkit.entity.Player::getName)
					.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
					.toList();
		}
		if (args.length == 3 && args[0].equalsIgnoreCase("wipe")) {
			return plugin.knownCounters().stream()
					.filter(counter -> counter.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT)))
					.toList();
		}
		return List.of();
	}
}
