package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.Punishment;
import dev.maliks.moderation.util.DurationParser;
import dev.maliks.moderation.util.TimeFormat;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

/** {@code /history <player> [limit]}. */
public final class HistoryCommand implements CommandExecutor, TabCompleter {

	private final MaliksModerationPlugin plugin;

	public HistoryCommand(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.mod.history")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length < 1) {
			plugin.messages().send(sender, "moderation.usage.history");
			return true;
		}

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		int limit = CommandSupport.parseLimit(args, 1, 10, 50);

		plugin.service().history(target.uuid(), limit).thenAccept(history -> plugin.scheduler().runSync(() -> {
			if (history.isEmpty()) {
				plugin.messages().send(sender, "moderation.history.empty", Placeholder.of("player", target.name()));
				return;
			}
			plugin.messages().send(sender, "moderation.history.header", Placeholder.of("player", target.name()),
					Placeholder.of("count", history.size()));
			for (Punishment punishment : history) {
				String duration = punishment.expiresAt() == null
						? plugin.durationText(sender, null)
						: DurationParser.format(Duration.ofMillis(punishment.expiresAt() - punishment.createdAt()));
				plugin.messages().send(sender, "moderation.history.line", Placeholder.of("id", punishment.id()),
						Placeholder.of("type", punishment.type().name().toLowerCase(Locale.ROOT)),
						Placeholder.of("date", TimeFormat.date(punishment.createdAt())),
						Placeholder.of("reason", punishment.reason()), Placeholder.of("actor", punishment.actorName()),
						Placeholder.of("duration", duration),
						Placeholder.of("status", plugin.statusText(sender, punishment)));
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
