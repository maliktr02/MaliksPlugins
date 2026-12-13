package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.Punishment;
import dev.maliks.api.moderation.PunishmentType;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

/** {@code /unmute <player|id>}. */
public final class UnmuteCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public UnmuteCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.unmute")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 1) {
			plugin.messages().send(sender, "moderation.usage.unmute");
			return true;
		}

		Long id = CommandSupport.parseId(args[0]);
		if (id != null) {
			plugin.service().find(id).thenAccept(found -> {
				if (found.isEmpty() || found.get().type() != PunishmentType.MUTE) {
					plugin.scheduler().runSync(() -> plugin.messages().send(sender, "moderation.unmute.not-muted",
							Placeholder.of("player", "#" + id)));
					return;
				}
				revoke(sender, found.get());
			});
			return true;
		}

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		plugin.service().activeMute(target.uuid()).thenAccept(found -> {
			if (found.isEmpty()) {
				plugin.scheduler().runSync(() -> plugin.messages().send(sender, "moderation.unmute.not-muted",
						Placeholder.of("player", target.name())));
				return;
			}
			revoke(sender, found.get());
		});
		return true;
	}

	private void revoke(CommandSender sender, Punishment punishment) {
		plugin.service()
				.revoke(punishment.id(), CommandSupport.actorUuid(sender), CommandSupport.actorName(sender), "Unmute")
				.thenAccept(changed -> plugin.scheduler().runSync(() -> {
					if (changed) {
						plugin.messages().send(sender, "moderation.unmute.done",
								Placeholder.of("player", punishment.targetName()));
					} else {
						plugin.messages().send(sender, "moderation.unmute.not-muted",
								Placeholder.of("player", punishment.targetName()));
					}
				}));
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		return args.length == 1 ? CommandSupport.completePlayers(args[0]) : List.of();
	}
}
