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
 * {@code /ban <player> [reason]} and
 * {@code /tempban <player> <duration> [reason]}.
 */
public final class BanCommand implements CommandExecutor, TabCompleter {

	private static final List<String> DURATIONS = List.of("1h", "1d", "7d", "30d");

	private final MaliksModerationPlugin plugin;
	private final boolean temporary;

	public BanCommand(MaliksModerationPlugin plugin, boolean temporary) {
		this.plugin = plugin;
		this.temporary = temporary;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		String permission = temporary ? "maliks.mod.tempban" : "maliks.mod.ban";
		if (!sender.hasPermission(permission)) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		int minimum = temporary ? 2 : 1;
		if (args.length < minimum) {
			plugin.messages().send(sender, temporary ? "moderation.usage.tempban" : "moderation.usage.ban");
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
		Duration banDuration = duration;

		Optional<CommandSupport.Target> resolved = CommandSupport.resolveTarget(args[0]);
		if (resolved.isEmpty()) {
			plugin.messages().send(sender, "moderation.target-unknown", Placeholder.of("name", args[0]));
			return true;
		}
		CommandSupport.Target target = resolved.get();
		String reason = CommandSupport.reason(args, reasonFrom, plugin.settings());
		PunishmentRequest request = new PunishmentRequest(PunishmentType.BAN, target.uuid(), target.name(),
				CommandSupport.actorUuid(sender), CommandSupport.actorName(sender), reason, duration);

		plugin.service().apply(request).thenAccept(punishment -> plugin.scheduler().runSync(() -> {
			plugin.messages().send(sender, "moderation.ban.applied", Placeholder.of("player", target.name()),
					Placeholder.of("reason", reason),
					Placeholder.of("duration", plugin.durationText(sender, banDuration)),
					Placeholder.of("id", punishment.id()));
			plugin.notifyStaff("moderation.ban.notify", Placeholder.of("actor", CommandSupport.actorName(sender)),
					Placeholder.of("player", target.name()), Placeholder.of("reason", reason),
					Placeholder.of("duration", plugin.durationText(banDuration)));

			if (!plugin.settings().kickOnBan()) {
				return;
			}
			Player online = Bukkit.getPlayer(target.uuid());
			if (online != null) {
				online.kick(plugin.messages().get(online, "moderation.ban.denied", Placeholder.of("reason", reason),
						Placeholder.of("duration", plugin.durationText(online, banDuration)),
						Placeholder.of("id", punishment.id())));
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
