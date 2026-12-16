package dev.maliks.kits.command;

import dev.maliks.kits.MaliksKitsPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /kits} command. */
public final class KitsCommand implements CommandExecutor {

	private final MaliksKitsPlugin plugin;

	public KitsCommand(MaliksKitsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.kits.menu")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		plugin.menu().open(player);
		return true;
	}
}
