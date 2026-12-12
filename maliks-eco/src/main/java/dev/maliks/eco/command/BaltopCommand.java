package dev.maliks.eco.command;

import dev.maliks.api.Placeholder;
import dev.maliks.eco.MaliksEcoPlugin;
import dev.maliks.eco.util.EcoFormat;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** {@code /baltop} command. */
public final class BaltopCommand implements CommandExecutor {

	private final MaliksEcoPlugin plugin;

	public BaltopCommand(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.eco.baltop")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		EcoFormat format = plugin.economyFormat();
		int limit = plugin.settings().baltopSize();
		plugin.economy().top(plugin.settings().currency(), limit)
				.thenAccept(entries -> plugin.scheduler().runSync(() -> {
					if (entries.isEmpty()) {
						plugin.messages().send(sender, "eco.baltop-empty");
						return;
					}
					plugin.messages().send(sender, "eco.baltop-header");
					int rank = 1;
					for (var entry : entries) {
						OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.uuid());
						String name = offline.getName() == null ? entry.uuid().toString() : offline.getName();
						plugin.messages().send(sender, "eco.baltop-line", Placeholder.of("rank", rank++),
								Placeholder.of("player", name),
								Placeholder.of("amount", format.amount(entry.balance())));
					}
				}));
		return true;
	}
}
