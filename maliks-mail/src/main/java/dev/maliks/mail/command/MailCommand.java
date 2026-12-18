package dev.maliks.mail.command;

import dev.maliks.api.Placeholder;
import dev.maliks.mail.MaliksMailPlugin;
import dev.maliks.mail.storage.MailRepository.Row;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /mail send|money|read|delete|clear|reload}. */
public final class MailCommand implements CommandExecutor, TabCompleter {

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	private static final int PREVIEW_LENGTH = 40;

	private final MaliksMailPlugin plugin;

	public MailCommand(MaliksMailPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "mail.usage");
			return true;
		}
		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "send" -> {
				return send(sender, args);
			}
			case "money" -> {
				return money(sender, args);
			}
			case "read" -> {
				return read(sender, args);
			}
			case "open" -> {
				return open(sender, args);
			}
			case "delete" -> {
				return delete(sender, args);
			}
			case "clear" -> {
				return clear(sender);
			}
			case "reload" -> {
				return reload(sender);
			}
			default -> {
				plugin.messages().send(sender, "mail.usage");
				return true;
			}
		}
	}

	private boolean send(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		if (args.length < 3) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		OfflinePlayer target = resolve(player, args[1]);
		if (target == null) {
			return true;
		}
		String body = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).replaceAll("\\s+", " ").trim();
		if (body.isEmpty()) {
			plugin.messages().send(player, "mail.empty-text");
			return true;
		}
		if (body.length() > plugin.settings().maxBodyLength()) {
			plugin.messages().send(player, "mail.too-long", Placeholder.of("max", plugin.settings().maxBodyLength()));
			return true;
		}
		plugin.send(player, target.getUniqueId(), target.getName(), body);
		return true;
	}

	private boolean money(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		if (args.length < 3) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		OfflinePlayer target = resolve(player, args[1]);
		if (target == null) {
			return true;
		}
		BigDecimal amount;
		try {
			amount = new BigDecimal(args[2]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		if (amount.signum() <= 0) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		amount = amount.setScale(2, java.math.RoundingMode.HALF_UP);
		plugin.sendMoney(player, target.getUniqueId(), target.getName(), amount);
		return true;
	}

	private boolean read(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		int page = 1;
		if (args.length >= 2) {
			try {
				page = Math.max(1, Integer.parseInt(args[1]));
			} catch (NumberFormatException ignored) {
				plugin.messages().send(player, "mail.usage");
				return true;
			}
		}
		readPage(player, page);
		return true;
	}

	private boolean open(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		long id;
		try {
			id = Long.parseLong(args[1]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		readOne(player, id);
		return true;
	}

	private void readPage(Player player, int page) {
		int size = plugin.settings().pageSize();
		plugin.complete(plugin.repository().count(player.getUniqueId()).thenCompose(total -> {
			int pages = Math.max(1, (total + size - 1) / size);
			int shown = Math.min(Math.max(1, page), pages);
			return plugin.repository().inbox(player.getUniqueId(), size, (shown - 1) * size)
					.thenApply(rows -> new Listing(total, pages, shown, rows));
		}), listing -> {
			if (listing.rows().isEmpty()) {
				plugin.messages().send(player, "mail.read-empty");
				return;
			}
			plugin.messages().send(player, "mail.read-header", Placeholder.of("page", listing.shown()),
					Placeholder.of("pages", listing.pages()));
			for (Row row : listing.rows()) {
				plugin.messages().send(player, "mail.read-entry", Placeholder.of("id", row.id()),
						Placeholder.of("sender", plugin.displayName(row.sender())),
						Placeholder.of("date", format(row.createdAt())),
						Placeholder.of("money", row.moneyCents() > 0 ? money(row) : ""),
						Placeholder.of("preview", preview(row.body())));
			}
		});
	}

	private record Listing(int total, int pages, int shown, List<Row> rows) {
	}

	private void readOne(Player player, long id) {
		plugin.complete(plugin.repository().find(player.getUniqueId(), id), found -> {
			if (found.isEmpty()) {
				plugin.messages().send(player, "mail.not-found", Placeholder.of("id", id));
				return;
			}
			Row row = found.get();
			plugin.repository().markRead(id).exceptionally(ignored -> null);
			plugin.messages().send(player, "mail.read-from", Placeholder.of("sender", plugin.displayName(row.sender())),
					Placeholder.of("date", format(row.createdAt())));
			if (!row.body().isEmpty()) {
				player.sendMessage(Component.text(row.body()));
			}
			if (row.moneyCents() > 0 && !row.claimed()) {
				claimMoney(player, row);
			}
		});
	}

	private void claimMoney(Player player, Row row) {
		plugin.complete(plugin.repository().claimMoney(row.id()), claimed -> {
			if (!claimed) {
				return; // another read claimed it first; the payout belongs there
			}
			BigDecimal amount = BigDecimal.valueOf(row.moneyCents(), 2);
			if (plugin.economy().deposit(player.getUniqueId(), amount)) {
				plugin.messages().send(player, "mail.read-money", Placeholder.of("money", plugin.format(amount)));
			} else {
				plugin.repository().unclaimMoney(row.id()).exceptionally(ignored -> null);
				plugin.messages().send(player, "mail.money-unavailable");
			}
		});
	}

	private boolean delete(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		long id;
		try {
			id = Long.parseLong(args[1]);
		} catch (NumberFormatException ignored) {
			plugin.messages().send(player, "mail.usage");
			return true;
		}
		plugin.complete(plugin.repository().delete(player.getUniqueId(), id), changed -> {
			if (changed == 0) {
				plugin.messages().send(player, "mail.not-found", Placeholder.of("id", id));
			} else {
				plugin.messages().send(player, "mail.deleted", Placeholder.of("id", id));
			}
		});
		return true;
	}

	private boolean clear(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "mail.player-only");
			return true;
		}
		plugin.complete(plugin.repository().clear(player.getUniqueId()),
				count -> plugin.messages().send(player, "mail.cleared", Placeholder.of("count", count)));
		return true;
	}

	private boolean reload(CommandSender sender) {
		if (!sender.hasPermission("maliks.mail.admin")) {
			plugin.messages().send(sender, "mail.no-permission");
			return true;
		}
		plugin.reload();
		plugin.messages().send(sender, "mail.reloaded");
		return true;
	}

	private OfflinePlayer resolve(CommandSender sender, String name) {
		OfflinePlayer target = Bukkit.getOfflinePlayer(name);
		if (target.getName() == null && !target.hasPlayedBefore()) {
			plugin.messages().send(sender, "mail.unknown-player", Placeholder.of("player", name));
			return null;
		}
		return target;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			List<String> options = new ArrayList<>(List.of("send", "money", "read", "open", "delete", "clear"));
			if (sender.hasPermission("maliks.mail.admin")) {
				options.add("reload");
			}
			return filter(options, args[0]);
		}
		if (args.length == 2 && List.of("send", "money").contains(args[0].toLowerCase(Locale.ROOT))) {
			return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
		}
		return List.of();
	}

	private static List<String> filter(List<String> options, String prefix) {
		String needle = prefix.toLowerCase(Locale.ROOT);
		return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).sorted().toList();
	}

	private String money(Row row) {
		return plugin.format(BigDecimal.valueOf(row.moneyCents(), 2));
	}

	private static String preview(String body) {
		String stripped = body.replaceAll("<[^>]*>", "").replace('&', '+');
		return stripped.length() <= PREVIEW_LENGTH ? stripped : stripped.substring(0, PREVIEW_LENGTH) + "…";
	}

	private static String format(long epochMillis) {
		return DATE.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
	}
}
