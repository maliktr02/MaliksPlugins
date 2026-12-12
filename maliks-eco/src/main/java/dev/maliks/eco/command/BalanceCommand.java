package dev.maliks.eco.command;

import dev.maliks.eco.MaliksEcoPlugin;
import dev.maliks.eco.util.EcoFormat;
import java.math.BigDecimal;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /balance [player]} command. */
public final class BalanceCommand implements CommandExecutor {

	private final MaliksEcoPlugin plugin;

	public BalanceCommand(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		EcoFormat format = plugin.economyFormat();

		UUID target;
		String targetName;
		boolean self;

		if (args.length >= 1) {
			if (!sender.hasPermission("maliks.eco.balance.others")) {
				plugin.messages().send(sender, "general.no-permission");
				return true;
			}
			OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(args[0]);
			if (offline == null) {
				plugin.messages().send(sender, "general.unknown-player",
						dev.maliks.api.Placeholder.of("name", args[0]));
				return true;
			}
			target = offline.getUniqueId();
			targetName = offline.getName() == null ? args[0] : offline.getName();
			self = sender instanceof Player player && player.getUniqueId().equals(target);
		} else {
			if (!sender.hasPermission("maliks.eco.balance")) {
				plugin.messages().send(sender, "general.no-permission");
				return true;
			}
			if (!(sender instanceof Player player)) {
				plugin.messages().send(sender, "general.player-only");
				return true;
			}
			target = player.getUniqueId();
			targetName = player.getName();
			self = true;
		}

		plugin.economy().balance(target).thenAccept(balance -> plugin.scheduler().runSync(() -> {
			String key = self ? "eco.balance" : "eco.balance-other";
			plugin.messages().send(sender, key, dev.maliks.api.Placeholder.of("player", targetName),
					dev.maliks.api.Placeholder.of("amount", format.amount(balance)));
		}));
		return true;
	}

	static BigDecimal parseAmount(String raw) {
		try {
			return new BigDecimal(raw.replace(',', '.'));
		} catch (NumberFormatException exception) {
			return null;
		}
	}
}
