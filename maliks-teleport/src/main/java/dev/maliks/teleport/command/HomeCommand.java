package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /home [name]} command. */
public final class HomeCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public HomeCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.home")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length > 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/home [name]"));
			return true;
		}
		String name = args.length == 0
				? plugin.settings().homes().defaultName()
				: args[0].trim().toLowerCase(Locale.ROOT);
		plugin.complete(plugin.repository().home(player.getUniqueId(), name), player, found -> {
			if (found.isEmpty()) {
				plugin.messages().send(player, "teleport.home.missing", Placeholder.of("name", name));
				return;
			}
			var home = found.get();
			Location location = plugin.location(player, home.world(), home.x(), home.y(), home.z(), home.yaw(),
					home.pitch());
			if (location != null) {
				plugin.teleport(player, location, "teleport.home.teleported", Placeholder.of("name", name));
			}
		});
		return true;
	}
}
