package dev.maliks.stats;

import dev.maliks.api.Placeholder;
import dev.maliks.api.stats.StatsPeriod;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * {@code /stats [player|top <counter> [period] [limit]]}.
 *
 * <p>
 * Storage reads run asynchronously; every answer is delivered back on the main
 * thread through the Core scheduler.
 */
public final class StatsCommand implements CommandExecutor, TabCompleter {

	private final MaliksStatsPlugin plugin;

	public StatsCommand(MaliksStatsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			if (!(sender instanceof Player player)) {
				plugin.messages().send(sender, "stats.player-only");
				return true;
			}
			showOverview(sender, player.getUniqueId(), displayName(player.getUniqueId()), StatsPeriod.ALL);
			return true;
		}

		if (args[0].equalsIgnoreCase("top")) {
			if (args.length < 2) {
				plugin.messages().send(sender, "stats.usage");
				return true;
			}
			String counter = normalizeCounter(args[1]);
			StatsPeriod period = args.length >= 3 ? parsePeriod(args[2]) : StatsPeriod.ALL;
			int limit = args.length >= 4 ? parseLimit(args[3]) : plugin.settings().leaderboardLimit();
			showTop(sender, counter, period, limit);
			return true;
		}

		if (!(sender instanceof Player viewer)) {
			plugin.messages().send(sender, "stats.player-only");
			return true;
		}
		OfflinePlayer target = resolveTarget(args[0]);
		if (target == null) {
			plugin.messages().send(sender, "stats.unknown-player", Placeholder.of("player", args[0]));
			return true;
		}
		if (!target.getUniqueId().equals(viewer.getUniqueId()) && !sender.hasPermission("maliks.stats.other")) {
			plugin.messages().send(sender, "stats.other-forbidden");
			return true;
		}
		StatsPeriod period = args.length >= 2 ? parsePeriod(args[1]) : StatsPeriod.ALL;
		showOverview(sender, target.getUniqueId(), displayName(target.getUniqueId()), period);
		return true;
	}

	private void showOverview(CommandSender sender, UUID target, String targetName, StatsPeriod period) {
		plugin.engine().countersOf(target, period).thenAccept(counters -> plugin.api().scheduler().runSync(() -> {
			if (counters.isEmpty()) {
				plugin.messages().send(sender, "stats.no-data", Placeholder.of("player", targetName));
				return;
			}
			plugin.messages().send(sender, "stats.header", Placeholder.of("player", targetName),
					Placeholder.of("period", period.key()));
			int limit = plugin.settings().overviewCounters();
			for (dev.maliks.api.stats.CounterValue counter : counters.stream().limit(limit).toList()) {
				plugin.messages().send(sender, "stats.entry",
						Placeholder.of("counter", CounterIds.display(counter.counter())),
						Placeholder.of("value", format(counter.counter(), counter.value())));
			}
		})).exceptionally(failure -> {
			plugin.getLogger().warning("Could not read statistics: " + failure.getMessage());
			return null;
		});
	}

	private void showTop(CommandSender sender, String counter, StatsPeriod period, int limit) {
		plugin.engine().leaderboard(counter, period, limit)
				.thenAccept(entries -> plugin.api().scheduler().runSync(() -> {
					if (entries.isEmpty()) {
						plugin.messages().send(sender, "stats.top-empty", Placeholder.of("counter", counter));
						return;
					}
					plugin.messages().send(sender, "stats.top-header", Placeholder.of("counter", counter),
							Placeholder.of("period", period.key()));
					int rank = 1;
					for (dev.maliks.api.stats.StatEntry entry : entries) {
						plugin.messages().send(sender, "stats.top-entry", Placeholder.of("rank", rank++),
								Placeholder.of("player", displayName(entry.player())),
								Placeholder.of("value", format(counter, entry.value())));
					}
				})).exceptionally(failure -> {
					plugin.getLogger().warning("Could not read the leaderboard: " + failure.getMessage());
					return null;
				});
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		boolean top = args.length > 0 && args[0].equalsIgnoreCase("top");
		if (args.length == 1) {
			return filter(List.of("top"), args[0]);
		}
		if (top && args.length == 2) {
			return plugin.knownCounters();
		}
		if (top && args.length == 3) {
			return filter(List.of("all", "day", "week", "month"), args[2]);
		}
		if (top && args.length == 4) {
			return filter(List.of("5", "10", "20", "50"), args[3]);
		}
		if (!top && args.length == 2) {
			return filter(List.of("all", "day", "week", "month"), args[1]);
		}
		return List.of();
	}

	// ---------------------------------------------------------------- helpers

	private static String format(String counter, long value) {
		if (CounterIds.isDuration(counter)) {
			return CounterIds.formatDuration(value);
		}
		return String.format(Locale.ROOT, "%,d", value);
	}

	/** Counters are stored upper case; qualified ids keep their prefix. */
	public static String normalizeCounter(String raw) {
		String trimmed = raw.trim();
		int dot = trimmed.indexOf('.');
		return dot < 0
				? trimmed.toLowerCase(Locale.ROOT)
				: trimmed.substring(0, dot).toLowerCase(Locale.ROOT) + "."
						+ trimmed.substring(dot + 1).toUpperCase(Locale.ROOT);
	}

	private static StatsPeriod parsePeriod(String raw) {
		StatsPeriod period = StatsPeriod.parse(raw);
		return period == null ? StatsPeriod.ALL : period;
	}

	private static int parseLimit(String raw) {
		try {
			return Math.max(1, Math.min(100, Integer.parseInt(raw)));
		} catch (NumberFormatException ignored) {
			return 10;
		}
	}

	private OfflinePlayer resolveTarget(String name) {
		try {
			OfflinePlayer target = Bukkit.getOfflinePlayer(name);
			return target.hasPlayedBefore() || target.isOnline() ? target : null;
		} catch (RuntimeException ignored) {
			return null;
		}
	}

	/** Name lookup on the main thread; uuids fall back to a short form. */
	static String displayName(UUID player) {
		OfflinePlayer offline = Bukkit.getOfflinePlayer(player);
		String name = offline.getName();
		return name != null ? name : "#" + player.toString().substring(0, 8);
	}

	private static List<String> filter(List<String> options, String prefix) {
		String lower = prefix.toLowerCase(Locale.ROOT);
		return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
	}
}
