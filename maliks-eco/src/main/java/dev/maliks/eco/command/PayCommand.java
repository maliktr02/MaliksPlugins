package dev.maliks.eco.command;

import dev.maliks.api.Placeholder;
import dev.maliks.eco.MaliksEcoPlugin;
import dev.maliks.eco.api.FailureReason;
import dev.maliks.eco.api.TransactionResult;
import dev.maliks.eco.util.EcoFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /pay <player> <amount>} command. */
public final class PayCommand implements CommandExecutor {

	private final MaliksEcoPlugin plugin;

	public PayCommand(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.eco.pay")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length < 2) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/pay <player> <amount>"));
			return true;
		}

		Player target = Bukkit.getPlayerExact(args[0]);
		if (target == null) {
			plugin.messages().send(player, "general.unknown-player", Placeholder.of("name", args[0]));
			return true;
		}
		if (target.getUniqueId().equals(player.getUniqueId())) {
			plugin.messages().send(player, "eco.pay-self");
			return true;
		}

		BigDecimal amount = BalanceCommand.parseAmount(args[1]);
		if (amount == null || amount.signum() <= 0) {
			plugin.messages().send(player, "general.invalid-number", Placeholder.of("input", args[1]));
			return true;
		}
		if (amount.compareTo(plugin.settings().minTransfer()) < 0) {
			plugin.messages().send(player, "eco.pay-min",
					Placeholder.of("min", plugin.economyFormat().amount(plugin.settings().minTransfer())));
			return true;
		}

		EcoFormat format = plugin.economyFormat();
		BigDecimal tax = BigDecimal.valueOf(plugin.settings().transferTax()).movePointLeft(2).multiply(amount)
				.setScale(2, RoundingMode.DOWN);
		BigDecimal received = amount.subtract(tax);
		UUID from = player.getUniqueId();
		UUID to = target.getUniqueId();
		String key = "pay:" + from + ":" + UUID.randomUUID();

		plugin.economy().transfer(from, to, plugin.settings().currency(), amount, from, key)
				.thenAccept(result -> plugin.scheduler().runSync(() -> {
					if (!result.success()) {
						sendFailure(player, result, amount);
						return;
					}
					plugin.messages().send(player, "eco.pay-sent", Placeholder.of("player", target.getName()),
							Placeholder.of("amount", format.amount(amount)),
							Placeholder.of("received", format.amount(received)),
							Placeholder.of("tax", format.amount(tax)));
					plugin.messages().send(target, "eco.pay-received", Placeholder.of("player", player.getName()),
							Placeholder.of("amount", format.amount(received)));
				}));
		return true;
	}

	private void sendFailure(Player player, TransactionResult result, BigDecimal amount) {
		EcoFormat format = plugin.economyFormat();
		if (result.reason() == FailureReason.INSUFFICIENT_FUNDS) {
			plugin.messages().send(player, "eco.pay-insufficient", Placeholder.of("amount", format.amount(amount)),
					Placeholder.of("balance", format.amount(result.balance())));
			return;
		}
		plugin.messages().send(player, "eco.pay-failed");
	}
}
