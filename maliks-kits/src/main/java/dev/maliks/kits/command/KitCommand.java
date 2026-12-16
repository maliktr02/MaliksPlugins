package dev.maliks.kits.command;

import dev.maliks.api.Placeholder;
import dev.maliks.kits.MaliksKitsPlugin;
import dev.maliks.kits.api.KitStatus;
import dev.maliks.kits.config.KitDefinition;
import dev.maliks.kits.util.Durations;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /kit [name]} command. */
public final class KitCommand implements CommandExecutor, TabCompleter {

	private final MaliksKitsPlugin plugin;

	public KitCommand(MaliksKitsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.kits.use")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length > 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/kit [name]"));
			return true;
		}
		if (args.length == 0) {
			list(player);
			return true;
		}
		plugin.complete(plugin.kitService().claim(player.getUniqueId(), args[0]), player,
				result -> plugin.announceClaim(player, result));
		return true;
	}

	private void list(Player player) {
		if (plugin.settings().kits().isEmpty()) {
			plugin.messages().send(player, "kits.list-empty");
			return;
		}
		plugin.complete(plugin.kitService().statuses(player.getUniqueId()), player, statuses -> {
			StringJoiner ids = new StringJoiner(", ");
			for (String id : plugin.settings().kits().keySet()) {
				ids.add(id);
			}
			plugin.messages().send(player, "kits.list-header", Placeholder.of("kits", ids.toString()));
			for (KitDefinition kit : plugin.settings().kits().values()) {
				String status = statusText(player, kit, statuses.get(kit.id()));
				plugin.messages().send(player, "kits.list-entry", Placeholder.of("kit", kit.id()),
						Placeholder.of("status", status));
			}
		});
	}

	private String statusText(Player player, KitDefinition kit, KitStatus status) {
		if (!plugin.kitService().canUse(player.getUniqueId(), kit)) {
			return plugin.messages().raw(player, "kits.status-locked");
		}
		if (status != null && status.claimed()) {
			return plugin.messages().raw(player, "kits.status-claimed");
		}
		if (status != null && status.remainingMillis() > 0L) {
			String template = plugin.messages().raw(player, "kits.status-cooldown");
			return template.replace("<time>", Durations.format(status.remainingMillis()));
		}
		return plugin.messages().raw(player, "kits.status-ready");
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length != 1 || !(sender instanceof Player player)) {
			return List.of();
		}
		String current = args[0].toLowerCase(java.util.Locale.ROOT);
		List<String> options = new ArrayList<>();
		for (KitDefinition kit : plugin.settings().kits().values()) {
			if (kit.id().startsWith(current) && plugin.kitService().canUse(player.getUniqueId(), kit)) {
				options.add(kit.id());
			}
		}
		return options;
	}
}
