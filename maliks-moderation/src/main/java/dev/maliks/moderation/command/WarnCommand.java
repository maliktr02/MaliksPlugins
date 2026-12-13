package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.moderation.api.PunishmentRequest;
import dev.maliks.moderation.api.PunishmentType;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /warn <player> [reason]}. */
public final class WarnCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public WarnCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.warn")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 1) {
			plugin.messages().send(sender, "moderation.usage.warn");
			return true;
		}

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		String reason = CommandSupport.reason(args, 1, plugin.settings());
		PunishmentRequest request = new PunishmentRequest(PunishmentType.WARN, target.uuid(), target.name(),
				CommandSupport.actorUuid(sender), CommandSupport.actorName(sender), reason, null);

		plugin.service().apply(request).thenAccept(punishment -> plugin.scheduler().runSync(() -> {
			plugin.messages().send(sender, "moderation.warn.applied", Placeholder.of("player", target.name()),
					Placeholder.of("reason", reason), Placeholder.of("id", punishment.id()));
			plugin.notifyStaff("moderation.warn.notify", Placeholder.of("actor", CommandSupport.actorName(sender)),
					Placeholder.of("player", target.name()), Placeholder.of("reason", reason));

			Player online = Bukkit.getPlayer(target.uuid());
			if (online != null) {
				plugin.messages().send(online, "moderation.warn.received", Placeholder.of("reason", reason));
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
