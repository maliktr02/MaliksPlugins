package dev.maliks.backpack.command;

import dev.maliks.api.Placeholder;
import dev.maliks.backpack.MaliksBackpackPlugin;
import dev.maliks.backpack.config.BackpackSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /backpack [list|ender|<name>|reload]}. */
public final class BackpackCommand implements CommandExecutor, TabCompleter {

	private final MaliksBackpackPlugin plugin;

	public BackpackCommand(MaliksBackpackPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		String sub = args.length == 0 ? "" : args[0].toLowerCase(java.util.Locale.ROOT);
		switch (sub) {
			case "reload" -> {
				if (!sender.hasPermission("maliks.backpack.admin")) {
					plugin.send(sender, "bp.no-permission");
					return true;
				}
				plugin.reload();
				plugin.send(sender, "bp.reloaded");
				return true;
			}
			case "list" -> {
				return list(sender);
			}
			case "ender" -> {
				return ender(sender);
			}
			case "" -> {
				return open(sender, plugin.settings().find("default").orElseThrow());
			}
			default -> {
				Optional<BackpackSettings.Backpack> found = plugin.settings().find(sub);
				if (found.isEmpty()) {
					plugin.send(sender, "bp.unknown", Placeholder.of("name", sub));
					return true;
				}
				return open(sender, found.get());
			}
		}
	}

	private boolean list(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.send(sender, "bp.player-only");
			return true;
		}
		plugin.send(player, "bp.list-header");
		for (BackpackSettings.Backpack backpack : plugin.settings().all()) {
			if (!canOpen(player, backpack)) {
				continue;
			}
			plugin.send(player, "bp.list-entry", Placeholder.of("name", backpack.id()),
					Placeholder.of("slots", backpack.slots()));
		}
		return true;
	}

	private boolean ender(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.send(sender, "bp.player-only");
			return true;
		}
		// Vanilla ender chest: the window is owned by Bukkit, so there is
		// nothing for this module to persist.
		player.openInventory(player.getEnderChest());
		return true;
	}

	private boolean open(CommandSender sender, BackpackSettings.Backpack backpack) {
		if (!(sender instanceof Player player)) {
			plugin.send(sender, "bp.player-only");
			return true;
		}
		if (!canOpen(player, backpack)) {
			plugin.send(player, "bp.no-permission");
			return true;
		}
		plugin.open(player, backpack);
		return true;
	}

	private static boolean canOpen(Player player, BackpackSettings.Backpack backpack) {
		return !backpack.locked() || player.hasPermission(backpack.permission());
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
		if (args.length != 1) {
			return List.of();
		}
		List<String> options = new ArrayList<>(List.of("list", "ender"));
		if (sender instanceof Player player) {
			for (BackpackSettings.Backpack backpack : plugin.settings().all()) {
				if (canOpen(player, backpack)) {
					options.add(backpack.id());
				}
			}
		}
		if (sender.hasPermission("maliks.backpack.admin")) {
			options.add("reload");
		}
		String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
		return options.stream().filter(option -> option.startsWith(prefix)).toList();
	}
}
