package dev.maliks.kits.command;

import dev.maliks.api.Placeholder;
import dev.maliks.kits.MaliksKitsPlugin;
import dev.maliks.kits.config.KitDefinition;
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

/** {@code /kitadmin <reload|reset <player> [kit]>} command. */
public final class KitAdminCommand implements CommandExecutor, TabCompleter {

	private static final String USAGE = "/kitadmin <reload|reset <player> [kit]>";

	private final MaliksKitsPlugin plugin;

	public KitAdminCommand(MaliksKitsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.kits.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
			plugin.reload();
			plugin.messages().send(sender, "general.reloaded");
			return true;
		}
		if (args.length == 2 || args.length == 3) {
			if (!args[0].equalsIgnoreCase("reset")) {
				plugin.messages().send(sender, "general.usage", Placeholder.of("usage", USAGE));
				return true;
			}
			OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(args[1]);
			if (offline == null) {
				plugin.messages().send(sender, "general.unknown-player", Placeholder.of("name", args[1]));
				return true;
			}
			String playerName = offline.getName() == null ? args[1] : offline.getName();
			if (args.length == 3) {
				KitDefinition kit = plugin.settings().kit(args[2]);
				if (kit == null) {
					plugin.messages().send(sender, "kits.unknown", Placeholder.of("kit", args[2]));
					return true;
				}
				plugin.kitService().reset(offline.getUniqueId(), kit.id()).thenRun(
						() -> plugin.scheduler().runSync(() -> plugin.messages().send(sender, "kits.admin.reset-kit",
								Placeholder.of("player", playerName), Placeholder.of("kit", kit.id()))));
				return true;
			}
			plugin.kitService().resetAll(offline.getUniqueId()).thenRun(() -> plugin.scheduler().runSync(
					() -> plugin.messages().send(sender, "kits.admin.reset", Placeholder.of("player", playerName))));
			return true;
		}
		plugin.messages().send(sender, "general.usage", Placeholder.of("usage", USAGE));
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.kits.admin")) {
			return List.of();
		}
		String current = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
		if (args.length == 1) {
			return List.of("reload", "reset").stream().filter(option -> option.startsWith(current)).toList();
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
			return Bukkit.getOnlinePlayers().stream().map(Player::getName)
					.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(current)).toList();
		}
		if (args.length == 3 && args[0].equalsIgnoreCase("reset")) {
			List<String> options = new ArrayList<>();
			for (KitDefinition kit : plugin.settings().kits().values()) {
				if (kit.id().startsWith(current)) {
					options.add(kit.id());
				}
			}
			return options;
		}
		return List.of();
	}
}
