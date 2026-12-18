package dev.maliks.jobs.command;

import dev.maliks.api.Placeholder;
import dev.maliks.api.stats.StatsPeriod;
import dev.maliks.jobs.MaliksJobsPlugin;
import dev.maliks.jobs.config.JobsSettings.Job;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /jobs browse|info|select|leave|top|cheat|reload}. */
public final class JobsCommand implements CommandExecutor, TabCompleter {

	private static final int DEFAULT_TOP_SIZE = 10;

	private final MaliksJobsPlugin plugin;

	public JobsCommand(MaliksJobsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0 || args[0].equalsIgnoreCase("browse")) {
			return browse(sender);
		}
		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "info" -> {
				return info(sender, args);
			}
			case "select" -> {
				return select(sender, args);
			}
			case "leave" -> {
				return leave(sender);
			}
			case "top" -> {
				return top(sender, args);
			}
			case "cheat" -> {
				return cheat(sender, args);
			}
			case "reload" -> {
				return reload(sender);
			}
			default -> {
				plugin.messages().send(sender, "jobs.usage");
				return true;
			}
		}
	}

	private boolean browse(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "jobs.usage");
			return true;
		}
		plugin.openBrowse(player);
		return true;
	}

	private boolean info(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "jobs.player-only");
			return true;
		}
		if (args.length >= 2) {
			Job job = findJob(sender, args[1]);
			if (job != null) {
				plugin.openInfo(player, job);
			}
			return true;
		}
		String jobId = plugin.engine().jobOf(player.getUniqueId());
		if (jobId == null) {
			plugin.messages().send(player, "jobs.none");
			return true;
		}
		plugin.job(jobId).ifPresentOrElse(job -> plugin.openInfo(player, job),
				() -> plugin.messages().send(player, "jobs.none"));
		return true;
	}

	private boolean select(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "jobs.player-only");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(sender, "jobs.usage");
			return true;
		}
		Job job = findJob(sender, args[1]);
		if (job != null) {
			plugin.selectJob(player, job);
		}
		return true;
	}

	private boolean leave(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "jobs.player-only");
			return true;
		}
		if (plugin.engine().jobOf(player.getUniqueId()) == null) {
			plugin.messages().send(player, "jobs.none");
			return true;
		}
		plugin.leaveJob(player);
		return true;
	}

	private boolean top(CommandSender sender, String[] args) {
		if (!sender.hasPermission("maliks.jobs.top")) {
			plugin.messages().send(sender, "jobs.no-permission");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(sender, "jobs.usage");
			return true;
		}
		Job job = findJob(sender, args[1]);
		if (job == null) {
			return true;
		}
		int limit = DEFAULT_TOP_SIZE;
		if (args.length >= 3) {
			try {
				limit = Math.max(1, Math.min(100, Integer.parseInt(args[2])));
			} catch (NumberFormatException ignored) {
				plugin.messages().send(sender, "jobs.usage");
				return true;
			}
		}
		String counter = plugin.settings().mirrorPrefix() + job.id();
		plugin.complete(plugin.stats().leaderboard(counter, StatsPeriod.ALL, limit), entries -> {
			if (entries.isEmpty()) {
				plugin.messages().send(sender, "jobs.no-progress");
				return;
			}
			plugin.messages().send(sender, "jobs.top-header", Placeholder.of("job", plain(job.display())));
			int rank = 1;
			for (var entry : entries) {
				plugin.messages().send(sender, "jobs.top-entry", Placeholder.of("rank", rank++),
						Placeholder.of("player", plugin.displayName(entry.player())),
						Placeholder.of("xp", entry.value()));
			}
		});
		return true;
	}

	private boolean cheat(CommandSender sender, String[] args) {
		if (!sender.hasPermission("maliks.jobs.admin")) {
			plugin.messages().send(sender, "jobs.no-permission");
			return true;
		}
		if (args.length < 4) {
			plugin.messages().send(sender, "jobs.usage");
			return true;
		}
		OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
		if (target.getName() == null && !target.hasPlayedBefore()) {
			plugin.messages().send(sender, "jobs.unknown-player", Placeholder.of("player", args[1]));
			return true;
		}
		Job job = findJob(sender, args[2]);
		if (job == null) {
			return true;
		}
		long xp;
		try {
			xp = Long.parseLong(args[3]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(sender, "jobs.usage");
			return true;
		}
		plugin.cheatXp(target.getUniqueId(), target.getName() != null ? target.getName() : args[1], job, xp, sender);
		return true;
	}

	private boolean reload(CommandSender sender) {
		if (!sender.hasPermission("maliks.jobs.admin")) {
			plugin.messages().send(sender, "jobs.no-permission");
			return true;
		}
		plugin.reload();
		plugin.messages().send(sender, "jobs.reloaded");
		return true;
	}

	private Job findJob(CommandSender sender, String id) {
		return plugin.job(id).orElseGet(() -> {
			plugin.messages().send(sender, "jobs.unknown", Placeholder.of("job", id));
			return null;
		});
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			List<String> options = new java.util.ArrayList<>(List.of("browse", "info", "select", "leave", "top"));
			if (sender.hasPermission("maliks.jobs.admin")) {
				options.addAll(List.of("cheat", "reload"));
			}
			return filter(options, args[0]);
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("cheat")) {
			return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()),
					args[1]);
		}
		if (args.length == 2 && List.of("info", "select", "top").contains(args[0].toLowerCase(Locale.ROOT))) {
			return filter(List.copyOf(plugin.settings().jobs().keySet()), args[1]);
		}
		if (args.length == 3 && args[0].equalsIgnoreCase("cheat")) {
			return filter(List.copyOf(plugin.settings().jobs().keySet()), args[2]);
		}
		return List.of();
	}

	private static List<String> filter(List<String> options, String prefix) {
		String needle = prefix.toLowerCase(Locale.ROOT);
		return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).sorted().toList();
	}

	private static String plain(String miniMessage) {
		return miniMessage.replaceAll("<[^>]+>", "").trim();
	}
}
