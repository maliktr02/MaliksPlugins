package dev.maliks.shop.command;

import dev.maliks.shop.MaliksShopPlugin;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * {@code /shop} opens the category overview, {@code /shop <category>} opens a
 * buy menu and {@code /shop sell} opens the sell menu.
 */
public final class ShopCommand implements CommandExecutor, TabCompleter {

	private final MaliksShopPlugin plugin;

	public ShopCommand(MaliksShopPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "shop.usage");
			return true;
		}
		if (args.length == 0) {
			plugin.openCategories(player);
			return true;
		}
		String argument = args[0].toLowerCase(Locale.ROOT);
		if (argument.equals("sell")) {
			if (!player.hasPermission("maliks.shop.sell")) {
				plugin.messages().send(player, "shop.sell-locked");
				return true;
			}
			plugin.openSell(player);
			return true;
		}
		plugin.openCategory(player, argument);
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length != 1) {
			return List.of();
		}
		String prefix = args[0].toLowerCase(Locale.ROOT);
		List<String> options = new java.util.ArrayList<>(plugin.settings().categories().keySet());
		options.add("sell");
		return options.stream().filter(option -> option.startsWith(prefix)).collect(Collectors.toList());
	}
}
