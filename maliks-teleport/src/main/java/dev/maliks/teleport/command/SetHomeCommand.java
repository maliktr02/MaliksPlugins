package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.Home;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /sethome [name]} command. */
public final class SetHomeCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public SetHomeCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.sethome")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length > 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/sethome [name]"));
			return true;
		}
		String name = args.length == 0
				? plugin.settings().homes().defaultName()
				: args[0].trim().toLowerCase(Locale.ROOT);
		int maxLength = plugin.settings().homes().maxNameLength();
		if (!dev.maliks.teleport.config.TeleportSettings.isValidName(name, maxLength)) {
			plugin.messages().send(player, "teleport.home.invalid-name", Placeholder.of("max", maxLength));
			return true;
		}
		Location location = player.getLocation();
		Home home = new Home(player.getUniqueId(), name, location.getWorld().getName(), location.getX(),
				location.getY(), location.getZ(), location.getYaw(), location.getPitch());
		int limit = plugin.homeLimit(player);
		plugin.complete(plugin.repository().saveHome(home, limit), player, saved -> {
			if (Boolean.TRUE.equals(saved)) {
				plugin.messages().send(player, "teleport.home.set", Placeholder.of("name", name));
			} else {
				plugin.messages().send(player, "teleport.home.limit", Placeholder.of("limit", limit));
			}
		});
		return true;
	}
}
