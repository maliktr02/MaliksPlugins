package dev.maliks.shop.command;

import dev.maliks.api.Placeholder;
import dev.maliks.shop.MaliksShopPlugin;
import dev.maliks.shop.config.ShopItem;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * {@code /shopadmin reload}, {@code /shopadmin reset <player> [item]} for
 * purchase counters and {@code /shopadmin prices reset [item]} for the market.
 */
public final class ShopAdminCommand implements CommandExecutor, TabCompleter {

	private final MaliksShopPlugin plugin;

	public ShopAdminCommand(MaliksShopPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 1 && args[0].toLowerCase(Locale.ROOT).equals("reload")) {
			plugin.reload();
			plugin.messages().send(sender, "shop.admin.reloaded");
			return true;
		}
		if (args.length >= 2 && args[0].toLowerCase(Locale.ROOT).equals("reset")) {
			resetPurchases(sender, args);
			return true;
		}
		if (args.length >= 2 && args[0].toLowerCase(Locale.ROOT).equals("prices")) {
			resetPrices(sender, args);
			return true;
		}
		plugin.messages().send(sender, "shop.admin.usage");
		return true;
	}

	private void resetPurchases(CommandSender sender, String[] args) {
		if (!args[1].isBlank() && args.length <= 3) {
			Player target = Bukkit.getPlayerExact(args[1]);
			if (target == null) {
				plugin.messages().send(sender, "shop.admin.player-offline", Placeholder.of("player", args[1]));
				return;
			}
			UUID playerId = target.getUniqueId();
			String item = null;
			if (args.length == 3) {
				ShopItem found = plugin.settings().items().get(args[2].toLowerCase(Locale.ROOT));
				if (found == null) {
					plugin.messages().send(sender, "shop.admin.unknown-item", Placeholder.of("item", args[2]));
					return;
				}
				item = found.id();
			}
			plugin.limits().reset(plugin.settings(), playerId, item).thenRun(() -> plugin.messages().send(sender,
					"shop.admin.purchases-reset", Placeholder.of("player", target.getName()))).exceptionally(error -> {
						plugin.getLogger().warning("Could not reset purchase counters: " + error.getMessage());
						return null;
					});
			return;
		}
		plugin.messages().send(sender, "shop.admin.usage");
	}

	private void resetPrices(CommandSender sender, String[] args) {
		if (!args[1].toLowerCase(Locale.ROOT).equals("reset")) {
			plugin.messages().send(sender, "shop.admin.usage");
			return;
		}
		String item = null;
		if (args.length == 3) {
			ShopItem found = plugin.settings().items().get(args[2].toLowerCase(Locale.ROOT));
			if (found == null) {
				plugin.messages().send(sender, "shop.admin.unknown-item", Placeholder.of("item", args[2]));
				return;
			}
			item = found.id();
		}
		if (item == null) {
			plugin.market().resetAll();
		} else {
			plugin.market().reset(item);
		}
		plugin.repository().clearMarket(item).thenRun(() -> plugin.messages().send(sender, "shop.admin.prices-reset"))
				.exceptionally(error -> {
					plugin.getLogger().warning("Could not clear market counters: " + error.getMessage());
					return null;
				});
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			return List.of("reload", "reset", "prices").stream().filter(option -> option.startsWith(args[0]))
					.collect(Collectors.toList());
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
			return Bukkit.getOnlinePlayers().stream().map(Player::getName)
					.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
					.collect(Collectors.toList());
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("prices")) {
			return List.of("reset").stream().filter(option -> option.startsWith(args[1])).collect(Collectors.toList());
		}
		if (args.length == 3) {
			return plugin.settings().items().keySet().stream()
					.filter(id -> id.startsWith(args[2].toLowerCase(Locale.ROOT))).collect(Collectors.toList());
		}
		return List.of();
	}
}
