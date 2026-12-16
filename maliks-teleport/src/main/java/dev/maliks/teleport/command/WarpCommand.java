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

/** {@code /warp [name]} command. */
public final class WarpCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public WarpCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.warp")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length > 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/warp [name]"));
			return true;
		}
		if (args.length == 0) {
			plugin.warpsMenu().open(player);
			return true;
		}
		String name = args[0].trim().toLowerCase(Locale.ROOT);
		plugin.complete(plugin.repository().warp(name), player, found -> {
			if (found.isEmpty()) {
				plugin.messages().send(player, "teleport.warp.missing", Placeholder.of("name", name));
				return;
			}
			var warp = found.get();
			if (!warp.isAllowed(player::hasPermission)) {
				plugin.messages().send(player, "teleport.warp.denied", Placeholder.of("name", name));
				return;
			}
			Location location = plugin.location(player, warp.world(), warp.x(), warp.y(), warp.z(), warp.yaw(),
					warp.pitch());
			if (location != null) {
				plugin.teleport(player, location, "teleport.warp.teleported", Placeholder.of("name", name));
			}
		});
		return true;
	}
}
