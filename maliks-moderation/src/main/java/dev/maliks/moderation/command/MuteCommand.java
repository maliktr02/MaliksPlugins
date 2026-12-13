package dev.maliks.moderation.command;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.PunishmentRequest;
import dev.maliks.api.moderation.PunishmentType;
import dev.maliks.moderation.util.DurationParser;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /mute <player> [reason]} and
 * {@code /tempmute <player> <duration> [reason]}.
 */
public final class MuteCommand implements CommandExecutor, TabCompleter {

	private static final List<String> DURATIONS = List.of("10m", "1h", "1d", "7d");

	private final MaliksModerationPlugin plugin;
	private final boolean temporary;

	public MuteCommand(MaliksModerationPlugin plugin, boolean temporary) {
		this.plugin = plugin;
		this.temporary = temporary;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		String permission = temporary ? "maliks.mod.tempmute" : "maliks.mod.mute";
		if (!sender.hasPermission(permission)) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		int minimum = temporary ? 2 : 1;
		if (args.length < minimum) {
			plugin.messages().send(sender, temporary ? "moderation.usage.tempmute" : "moderation.usage.mute");
			return true;
		}

		Duration duration = null;
		int reasonFrom = 1;
		if (temporary) {
			duration = DurationParser.parse(args[1]);
			if (duration == null) {
				plugin.messages().send(sender, "moderation.invalid-duration", Placeholder.of("input", args[1]));
				return true;
			}
			reasonFrom = 2;
		}
		Duration muteDuration = duration;

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		String reason = CommandSupport.reason(args, reasonFrom, plugin.settings());
		PunishmentRequest request = new PunishmentRequest(PunishmentType.MUTE, target.uuid(), target.name(),
				CommandSupport.actorUuid(sender), CommandSupport.actorName(sender), reason, duration);

		plugin.service().apply(request).thenAccept(punishment -> plugin.scheduler().runSync(() -> {
			plugin.messages().send(sender, "moderation.mute.applied", Placeholder.of("player", target.name()),
					Placeholder.of("reason", reason),
					Placeholder.of("duration", plugin.durationText(sender, muteDuration)),
					Placeholder.of("id", punishment.id()));
			plugin.notifyStaff("moderation.mute.notify", Placeholder.of("actor", CommandSupport.actorName(sender)),
					Placeholder.of("player", target.name()), Placeholder.of("reason", reason),
					Placeholder.of("duration", plugin.durationText(muteDuration)));

			Player online = Bukkit.getPlayer(target.uuid());
			if (online != null) {
				plugin.messages().send(online, "moderation.mute.received", Placeholder.of("reason", reason),
						Placeholder.of("duration", plugin.durationText(online, muteDuration)));
			}
		}));
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length == 1) {
			return CommandSupport.completePlayers(args[0]);
		}
		if (temporary && args.length == 2) {
			return DURATIONS.stream().filter(value -> value.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
		}
		return List.of();
	}
}
