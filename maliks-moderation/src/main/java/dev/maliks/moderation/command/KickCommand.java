package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.PunishmentRequest;
import dev.maliks.api.moderation.PunishmentType;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /kick <player> [reason]}. */
public final class KickCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public KickCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.kick")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 1) {
			plugin.messages().send(sender, "moderation.usage.kick");
			return true;
		}

		Player online = Bukkit.getPlayerExact(args[0]);
		if (online == null) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		String reason = CommandSupport.reason(args, 1, plugin.settings());
		PunishmentRequest request = new PunishmentRequest(PunishmentType.KICK, online.getUniqueId(), online.getName(),
				CommandSupport.actorUuid(sender), CommandSupport.actorName(sender), reason, null);

		plugin.service().apply(request).thenAccept(punishment -> plugin.scheduler().runSync(() -> {
			plugin.messages().send(sender, "moderation.kick.applied", Placeholder.of("player", online.getName()),
					Placeholder.of("reason", reason));
			plugin.notifyStaff("moderation.kick.notify", Placeholder.of("actor", CommandSupport.actorName(sender)),
					Placeholder.of("player", online.getName()), Placeholder.of("reason", reason));
			if (online.isOnline()) {
				online.kick(plugin.messages().get("moderation.kick.reason", Placeholder.of("reason", reason)));
			}
		}));
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		return args.length == 1 ? CommandSupport.completePlayers(args[0]) : List.of();
	}
}
