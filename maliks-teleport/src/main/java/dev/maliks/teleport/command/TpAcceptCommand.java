package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.teleport.RequestManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /tpaccept [player]} command. */
public final class TpAcceptCommand implements CommandExecutor, TabCompleter {

	private final MaliksTeleportPlugin plugin;

	public TpAcceptCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.tpaccept")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length > 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/tpaccept [player]"));
			return true;
		}
		Optional<RequestManager.Request> removed;
		if (args.length == 0) {
			removed = plugin.requests().removeLatest(player.getUniqueId());
			if (removed.isEmpty()) {
				plugin.messages().send(player, "teleport.tpa.none");
				return true;
			}
		} else {
			UUID requesterId = RequestCommands.resolvePlayerId(args[0]);
			if (requesterId == null) {
				plugin.messages().send(player, "general.unknown-player", Placeholder.of("name", args[0]));
				return true;
			}
			removed = plugin.requests().remove(player.getUniqueId(), requesterId);
			if (removed.isEmpty()) {
				plugin.messages().send(player, "teleport.tpa.unknown", Placeholder.of("player", args[0]));
				return true;
			}
		}
		RequestManager.Request request = removed.get();
		Player requester = Bukkit.getPlayer(request.requester());
		if (requester == null) {
			plugin.messages().send(player, "teleport.tpa.offline",
					Placeholder.of("player", args.length == 1 ? args[0] : "requester"));
			return true;
		}
		plugin.messages().send(player, "teleport.tpa.accepted-target", Placeholder.of("player", requester.getName()));
		plugin.messages().send(requester, "teleport.tpa.accepted", Placeholder.of("player", player.getName()));
		if (request.type() == RequestManager.Type.TO_TARGET) {
			Location destination = player.getLocation().clone();
			plugin.teleport(requester, destination, "teleport.tpa.teleported",
					Placeholder.of("player", player.getName()));
		} else {
			Location destination = requester.getLocation().clone();
			plugin.teleport(player, destination, "teleport.tpa.teleported",
					Placeholder.of("player", requester.getName()));
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length != 1 || !(sender instanceof Player player)) {
			return List.of();
		}
		String prefix = args[0].toLowerCase(Locale.ROOT);
		List<String> names = new ArrayList<>();
		for (RequestManager.Request request : plugin.requests().inbox(player.getUniqueId())) {
			OfflinePlayer requester = Bukkit.getOfflinePlayer(request.requester());
			String name = requester.getName();
			if (name != null && name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
				names.add(name);
			}
		}
		return names;
	}
}
