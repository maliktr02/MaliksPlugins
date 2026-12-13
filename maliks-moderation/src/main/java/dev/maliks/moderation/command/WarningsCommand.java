package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.Punishment;
import dev.maliks.moderation.util.TimeFormat;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

/** {@code /warnings <player> [limit]}. */
public final class WarningsCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public WarningsCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.warnings")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 1) {
			plugin.messages().send(sender, "moderation.usage.warnings");
			return true;
		}

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		int limit = CommandSupport.parseLimit(args, 1, 10, 50);

		plugin.service().warnings(target.uuid(), limit).thenAccept(warnings -> plugin.scheduler().runSync(() -> {
			if (warnings.isEmpty()) {
				plugin.messages().send(sender, "moderation.warnings.empty", Placeholder.of("player", target.name()));
				return;
			}
			plugin.messages().send(sender, "moderation.warnings.header", Placeholder.of("player", target.name()),
					Placeholder.of("count", warnings.size()));
			for (Punishment warning : warnings) {
				plugin.messages().send(sender, "moderation.warnings.line", Placeholder.of("id", warning.id()),
						Placeholder.of("date", TimeFormat.date(warning.createdAt())),
						Placeholder.of("reason", warning.reason()),
						Placeholder.of("status", plugin.statusText(sender, warning)));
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
