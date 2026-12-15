package dev.maliks.rewards.command;

import dev.maliks.api.Placeholder;
import dev.maliks.rewards.MaliksRewardsPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /rewards} command. */
public final class RewardsCommand implements CommandExecutor, TabCompleter {

	private static final List<String> SUBCOMMANDS = List.of("menu", "daily", "streak", "claim", "reload", "reset");

	private final MaliksRewardsPlugin plugin;

	public RewardsCommand(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (args.length == 0) {
			if (sender instanceof Player player) {
				if (!player.hasPermission("maliks.rewards.menu")) {
					plugin.messages().send(player, "general.no-permission");
					return true;
				}
				openMenu(player);
			} else {
				usage(sender);
			}
			return true;
		}
		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "menu" -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "general.player-only");
					return true;
				}
				if (!player.hasPermission("maliks.rewards.menu")) {
					plugin.messages().send(player, "general.no-permission");
					return true;
				}
				openMenu(player);
			}
			case "daily" -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "general.player-only");
					return true;
				}
				if (!player.hasPermission("maliks.rewards.daily")) {
					plugin.messages().send(player, "general.no-permission");
					return true;
				}
				plugin.claimDaily(player, true);
			}
			case "streak" -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "general.player-only");
					return true;
				}
				plugin.rewardsService().dailyStatus(player.getUniqueId())
						.thenAccept(status -> plugin.scheduler().runSync(() -> plugin.messages().send(player,
								"rewards.daily.streak", Placeholder.of("streak", status.streak()))));
			}
			case "claim" -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "general.player-only");
					return true;
				}
				if (args.length < 2) {
					usage(sender);
					return true;
				}
				String id = args[1].trim().toLowerCase(Locale.ROOT);
				if (plugin.questService().definition(id) != null) {
					plugin.claimQuest(player, id);
				} else if (plugin.conditionalService().definitions().containsKey(id)) {
					plugin.claimConditional(player, id);
				} else {
					plugin.messages().send(player, "rewards.conditional.unknown", Placeholder.of("reward", args[1]));
				}
			}
			case "reload" -> {
				if (!requireAdmin(sender)) {
					return true;
				}
				plugin.reload();
				plugin.messages().send(sender, "general.reloaded");
			}
			case "reset" -> {
				if (!requireAdmin(sender)) {
					return true;
				}
				if (args.length < 2) {
					usage(sender);
					return true;
				}
				OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(args[1]);
				if (offline == null) {
					plugin.messages().send(sender, "general.unknown-player", Placeholder.of("name", args[1]));
					return true;
				}
				String name = offline.getName() == null ? args[1] : offline.getName();
				plugin.resetPlayer(offline.getUniqueId()).thenRun(() -> plugin.scheduler().runSync(
						() -> plugin.messages().send(sender, "rewards.admin.reset", Placeholder.of("player", name))));
			}
			default -> usage(sender);
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length == 1) {
			String current = args[0].toLowerCase(Locale.ROOT);
			List<String> options = new ArrayList<>();
			for (String sub : SUBCOMMANDS) {
				if (sub.equals("reload") || sub.equals("reset")) {
					if (!sender.hasPermission("maliks.rewards.admin")) {
						continue;
					}
				}
				if (sub.startsWith(current)) {
					options.add(sub);
				}
			}
			return options;
		}
		if (args.length == 2) {
			String current = args[1].toLowerCase(Locale.ROOT);
			if (args[0].equalsIgnoreCase("claim")) {
				List<String> ids = new ArrayList<>(plugin.questService().definitions().keySet());
				ids.addAll(plugin.conditionalService().definitions().keySet());
				return ids.stream().filter(id -> id.startsWith(current)).sorted().toList();
			}
			if (args[0].equalsIgnoreCase("reset") && sender.hasPermission("maliks.rewards.admin")) {
				return Bukkit.getOnlinePlayers().stream().map(Player::getName)
						.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(current)).toList();
			}
		}
		return List.of();
	}

	private boolean requireAdmin(CommandSender sender) {
		if (!sender.hasPermission("maliks.rewards.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return false;
		}
		return true;
	}

	private void openMenu(Player player) {
		plugin.menu().open(plugin, player);
	}

	private void usage(CommandSender sender) {
		plugin.messages().send(sender, "general.usage",
				Placeholder.of("usage", "/rewards <menu|daily|streak|claim <id>|reload|reset <player>>"));
	}
}
