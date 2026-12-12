package dev.maliks.eco.command;

import dev.maliks.api.Placeholder;
import dev.maliks.eco.MaliksEcoPlugin;
import dev.maliks.eco.api.TransactionResult;
import dev.maliks.eco.util.EcoFormat;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /eco give|take|set|reset <player> <amount>} administration command.
 */
public final class EcoAdminCommand implements TabExecutor {

	private static final List<String> SUBCOMMANDS = List.of("give", "take", "set", "reset");

	private final MaliksEcoPlugin plugin;

	public EcoAdminCommand(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.eco.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(sender, "general.usage",
					Placeholder.of("usage", "/eco <give|take|set|reset> <player> <amount>"));
			return true;
		}

		String action = args[0].toLowerCase(Locale.ROOT);
		if (!SUBCOMMANDS.contains(action)) {
			plugin.messages().send(sender, "general.usage",
					Placeholder.of("usage", "/eco <give|take|set|reset> <player> <amount>"));
			return true;
		}
		OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
		if (target == null) {
			plugin.messages().send(sender, "general.unknown-player", Placeholder.of("name", args[1]));
			return true;
		}
		String targetName = target.getName() == null ? args[1] : target.getName();
		UUID uuid = target.getUniqueId();
		EcoFormat format = plugin.economyFormat();

		BigDecimal amount;
		if (action.equals("reset")) {
			amount = BigDecimal.ZERO;
		} else {
			if (args.length < 3) {
				plugin.messages().send(sender, "general.usage",
						Placeholder.of("usage", "/eco " + action + " <player> <amount>"));
				return true;
			}
			amount = BalanceCommand.parseAmount(args[2]);
			if (amount == null || amount.signum() < 0) {
				plugin.messages().send(sender, "general.invalid-number", Placeholder.of("input", args[2]));
				return true;
			}
		}

		String currency = plugin.settings().currency();
		String reason = "admin-" + action;
		java.util.concurrent.CompletableFuture<TransactionResult> future = switch (action) {
			case "give" -> plugin.economy().deposit(uuid, currency, amount, reason);
			case "take" -> plugin.economy().withdraw(uuid, currency, amount, reason);
			default -> plugin.economy().set(uuid, currency, amount, reason);
		};

		future.thenAccept(result -> plugin.scheduler().runSync(() -> {
			if (!result.success()) {
				plugin.messages().send(sender, "eco.admin-failed", Placeholder.of("player", targetName),
						Placeholder.of("balance", format.amount(result.balance())));
				return;
			}
			plugin.messages().send(sender, "eco.admin-" + action, Placeholder.of("player", targetName),
					Placeholder.of("amount", format.amount(amount)),
					Placeholder.of("balance", format.amount(result.balance())));
		}));
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.eco.admin")) {
			return List.of();
		}
		if (args.length == 1) {
			String current = args[0].toLowerCase(Locale.ROOT);
			return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(current)).toList();
		}
		if (args.length == 2) {
			String current = args[1].toLowerCase(Locale.ROOT);
			return Bukkit.getOnlinePlayers().stream().map(player -> player.getName())
					.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(current)).toList();
		}
		return List.of();
	}
}
