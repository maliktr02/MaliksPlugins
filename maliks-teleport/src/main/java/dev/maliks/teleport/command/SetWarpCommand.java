package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.Warp;
import dev.maliks.teleport.config.TeleportSettings;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /setwarp <name> [permission]} command. */
public final class SetWarpCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public SetWarpCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.setwarp")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length == 0 || args.length > 2) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/setwarp <name> [permission]"));
			return true;
		}
		String name = args[0].trim().toLowerCase(Locale.ROOT);
		int maxLength = plugin.settings().warps().maxNameLength();
		if (!TeleportSettings.isValidName(name, maxLength)) {
			plugin.messages().send(player, "teleport.warp.invalid-name", Placeholder.of("max", maxLength));
			return true;
		}
		String permission = args.length == 2 ? args[1].trim() : "";
		Location location = player.getLocation();
		Warp warp = new Warp(name, location.getWorld().getName(), location.getX(), location.getY(), location.getZ(),
				location.getYaw(), location.getPitch(), permission);
		plugin.complete(plugin.repository().saveWarp(warp, player.getName()), player,
				ignored -> plugin.messages().send(player, "teleport.warp.set", Placeholder.of("name", name)));
		return true;
	}
}
