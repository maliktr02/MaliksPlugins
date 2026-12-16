package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.teleport.RequestManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /tpa <player>} and {@code /tpahere <player>} commands. */
public final class TpaCommand implements CommandExecutor, TabCompleter {

	private final MaliksTeleportPlugin plugin;
	private final RequestManager.Type type;

	public TpaCommand(MaliksTeleportPlugin plugin, RequestManager.Type type) {
		this.plugin = plugin;
		this.type = type;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		boolean here = type == RequestManager.Type.HERE;
		String permission = here ? "maliks.teleport.tpahere" : "maliks.teleport.tpa";
		if (!player.hasPermission(permission)) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (!plugin.settings().tpa().enabled()) {
			plugin.messages().send(player, "teleport.tpa.disabled");
			return true;
		}
		String usage = here ? "/tpahere <player>" : "/tpa <player>";
		if (args.length != 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", usage));
			return true;
		}
		Player target = Bukkit.getPlayer(args[0]);
		if (target == null) {
			plugin.messages().send(player, "general.unknown-player", Placeholder.of("name", args[0]));
			return true;
		}
		if (target.getUniqueId().equals(player.getUniqueId())) {
			plugin.messages().send(player, "teleport.tpa.self");
			return true;
		}
		int timeout = plugin.settings().tpa().requestTimeoutSeconds();
		int maxOutgoing = plugin.settings().tpa().maxOutgoing();
		RequestManager.AddResult result = plugin.requests().add(player.getUniqueId(), target.getUniqueId(), type,
				timeout, maxOutgoing);
		switch (result) {
			case ADDED -> {
				plugin.messages().send(player, here ? "teleport.tpa.sent-here" : "teleport.tpa.sent",
						Placeholder.of("player", target.getName()));
				plugin.messages().send(target, here ? "teleport.tpa.received-here" : "teleport.tpa.received",
						Placeholder.of("player", player.getName()));
			}
			case DUPLICATE ->
				plugin.messages().send(player, "teleport.tpa.busy", Placeholder.of("player", target.getName()));
			case LIMIT_REACHED ->
				plugin.messages().send(player, "teleport.tpa.too-many", Placeholder.of("max", maxOutgoing));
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
		for (Player online : Bukkit.getOnlinePlayers()) {
			if (!online.getUniqueId().equals(player.getUniqueId())
					&& online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
				names.add(online.getName());
			}
		}
		return names;
	}
}
