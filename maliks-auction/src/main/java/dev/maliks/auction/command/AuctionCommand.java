package dev.maliks.auction.command;

import dev.maliks.api.Placeholder;
import dev.maliks.auction.MaliksAuctionPlugin;
import dev.maliks.auction.config.AuctionSettings;
import dev.maliks.auction.menu.AuctionMenus;
import dev.maliks.auction.storage.AuctionRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /ah browse|sell|collect|cancel|remove|inspect|reload}. */
public final class AuctionCommand implements CommandExecutor, TabCompleter {

	private final MaliksAuctionPlugin plugin;

	public AuctionCommand(MaliksAuctionPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "ah.usage");
			return true;
		}
		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "browse" -> {
				return browse(sender, args);
			}
			case "sell" -> {
				return sell(sender, args);
			}
			case "collect" -> {
				return collect(sender);
			}
			case "cancel" -> {
				return cancel(sender, args);
			}
			case "remove" -> {
				return remove(sender, args);
			}
			case "inspect", "info" -> {
				return inspect(sender, args);
			}
			case "reload" -> {
				return reload(sender);
			}
			default -> {
				plugin.messages().send(sender, "ah.usage");
				return true;
			}
		}
	}

	private boolean browse(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "ah.player-only");
			return true;
		}
		int page = 1;
		if (args.length >= 2) {
			try {
				page = Math.max(1, Integer.parseInt(args[1]));
			} catch (NumberFormatException ignored) {
				plugin.messages().send(player, "ah.usage");
				return true;
			}
		}
		plugin.openBrowse(player, page);
		return true;
	}

	private boolean sell(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "ah.player-only");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(player, "ah.usage");
			return true;
		}
		ItemStack held = player.getInventory().getItemInMainHand();
		if (held.getType() == Material.AIR) {
			plugin.messages().send(player, "ah.no-item");
			return true;
		}
		BigDecimal price;
		try {
			price = new BigDecimal(args[1]).setScale(2, java.math.RoundingMode.HALF_UP);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(player, "ah.bad-price");
			return true;
		}
		if (price.signum() <= 0) {
			plugin.messages().send(player, "ah.bad-price");
			return true;
		}
		boolean bin = true;
		long duration = plugin.settings().maxDurationMinutes();
		if (args.length >= 3 && !args[2].equalsIgnoreCase("bin")) {
			OptionalLong minutes = AuctionSettings.parseDuration(args[2]);
			if (minutes.isEmpty()) {
				plugin.messages().send(player, "ah.bad-duration");
				return true;
			}
			bin = false;
			duration = minutes.getAsLong();
		}
		if (!plugin.economy().available()) {
			plugin.messages().send(player, "ah.money-unavailable");
			return true;
		}
		plugin.sell(player, held, price, bin, duration);
		return true;
	}

	private boolean collect(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "ah.player-only");
			return true;
		}
		plugin.collect(player);
		return true;
	}

	private boolean cancel(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "ah.player-only");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(player, "ah.usage");
			return true;
		}
		long id;
		try {
			id = Long.parseLong(args[1]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(player, "ah.usage");
			return true;
		}
		plugin.complete(plugin.repository().find(id), found -> {
			if (found.isEmpty() || !found.get().seller().equals(player.getUniqueId())
					|| !dev.maliks.auction.storage.AuctionRepository.ACTIVE.equals(found.get().status())) {
				plugin.messages().send(player, "ah.not-found", dev.maliks.api.Placeholder.of("id", id));
				return;
			}
			plugin.cancel(player, found.get());
		});
		return true;
	}

	private boolean remove(CommandSender sender, String[] args) {
		if (!sender.hasPermission("maliks.auction.admin")) {
			plugin.messages().send(sender, "ah.no-permission");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(sender, "ah.usage");
			return true;
		}
		long id;
		try {
			id = Long.parseLong(args[1]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(sender, "ah.usage");
			return true;
		}
		plugin.complete(plugin.repository().find(id), found -> {
			if (found.isEmpty() || !AuctionRepository.ACTIVE.equals(found.get().status())) {
				plugin.messages().send(sender, "ah.not-found", Placeholder.of("id", id));
				return;
			}
			plugin.adminRemove(sender, found.get());
		});
		return true;
	}

	private boolean inspect(CommandSender sender, String[] args) {
		if (args.length < 2) {
			plugin.messages().send(sender, "ah.usage");
			return true;
		}
		long id;
		try {
			id = Long.parseLong(args[1]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(sender, "ah.usage");
			return true;
		}
		plugin.complete(plugin.repository().find(id), found -> {
			if (found.isEmpty()) {
				plugin.messages().send(sender, "ah.not-found", Placeholder.of("id", id));
				return;
			}
			sendInspect(sender, found.get());
		});
		return true;
	}

	private void sendInspect(CommandSender sender, AuctionRepository.Row row) {
		plugin.messages().send(sender, "ah.inspect-header", Placeholder.of("id", row.id()));
		plugin.messages().send(sender, "ah.inspect-item", Placeholder.of("item", plugin.itemDisplay(row)));
		plugin.messages().send(sender, "ah.lore-seller", Placeholder.of("seller", plugin.displayName(row.seller())));
		if (AuctionRepository.MODE_BIN.equals(row.mode())) {
			plugin.messages().send(sender, "ah.inspect-bin",
					Placeholder.of("money", plugin.format(BigDecimal.valueOf(row.priceCents(), 2))));
		} else if (row.bidCents() > 0) {
			plugin.messages().send(sender, "ah.inspect-auction",
					Placeholder.of("money", plugin.format(BigDecimal.valueOf(row.bidCents(), 2))),
					Placeholder.of("price", plugin.format(BigDecimal.valueOf(row.priceCents(), 2))),
					Placeholder.of("time", AuctionMenus.remaining(row.expiresAt())));
		} else {
			plugin.messages().send(sender, "ah.inspect-nobid",
					Placeholder.of("price", plugin.format(BigDecimal.valueOf(row.priceCents(), 2))),
					Placeholder.of("time", AuctionMenus.remaining(row.expiresAt())));
		}
		if (row.bidder() != null) {
			plugin.messages().send(sender, "ah.inspect-bidder",
					Placeholder.of("bidder", plugin.displayName(row.bidder())));
		}
		if (row.buyer() != null) {
			plugin.messages().send(sender, "ah.inspect-buyer",
					Placeholder.of("buyer", plugin.displayName(row.buyer())));
		}
		plugin.messages().send(sender, "ah.lore-status", Placeholder.of("status", row.status()));
	}

	private boolean reload(CommandSender sender) {
		if (!sender.hasPermission("maliks.auction.admin")) {
			plugin.messages().send(sender, "ah.no-permission");
			return true;
		}
		plugin.reload();
		plugin.messages().send(sender, "ah.reloaded");
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			List<String> options = new ArrayList<>(List.of("browse", "sell", "collect", "cancel"));
			if (sender.hasPermission("maliks.auction.admin")) {
				options.add("reload");
				options.add("remove");
			}
			options.add("inspect");
			return filter(options, args[0]);
		}
		if (args.length == 3 && args[0].equalsIgnoreCase("sell")) {
			return filter(List.of("bin", "10m", "1h", "2d"), args[2]);
		}
		return List.of();
	}

	private static List<String> filter(List<String> options, String prefix) {
		String needle = prefix.toLowerCase(Locale.ROOT);
		return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).sorted().toList();
	}
}
