package dev.maliks.ac.command;

import dev.maliks.ac.MaliksAcPlugin;
import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.api.Violation;
import dev.maliks.ac.config.AcSettings;
import dev.maliks.api.Placeholder;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /ac status|violations|reset|alerts|reload}. */
public final class AcCommand implements TabExecutor {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final int DEFAULT_LIMIT = 10;
	private static final int MAX_LIMIT = 50;

	private final MaliksAcPlugin plugin;

	public AcCommand(MaliksAcPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "ac.usage.main");
			return true;
		}
		String action = args[0].toLowerCase(Locale.ROOT);
		switch (action) {
			case "status" -> {
				if (!sender.hasPermission("maliks.ac.command")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				sendStatus(sender);
			}
			case "violations" -> {
				if (!sender.hasPermission("maliks.ac.command")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				sendViolations(sender, args);
			}
			case "reset" -> {
				if (!sender.hasPermission("maliks.ac.admin")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				reset(sender, args);
			}
			case "alerts" -> toggleAlerts(sender);
			case "reload" -> {
				if (!sender.hasPermission("maliks.ac.admin")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				plugin.reload();
				plugin.messages().send(sender, "general.reloaded");
			}
			default -> plugin.messages().send(sender, "ac.usage.main");
		}
		return true;
	}

	private void sendStatus(CommandSender sender) {
		AcSettings settings = plugin.settings();
		plugin.messages().send(sender, "ac.status.header");
		plugin.messages().send(sender, "ac.status.state", Placeholder.of("state", state(sender, settings.enabled())),
				Placeholder.of("worlds", settings.disabledWorlds().size()));
		plugin.messages().send(sender, "ac.status.tps",
				Placeholder.of("tps", String.format(Locale.ROOT, "%.2f", plugin.tps())));
		AcSettings.ViolationSettings violations = settings.violations();
		plugin.messages().send(sender, "ac.status.auto",
				Placeholder.of("state", state(sender, violations.autoPunish())),
				Placeholder.of("type", violations.autoPunishType().key()),
				Placeholder.of("level", violations.autoPunishAfter()));
		plugin.messages().send(sender, "ac.status.total", Placeholder.of("total", plugin.totalViolations()));
		if (sender instanceof Player player) {
			plugin.messages().send(sender, "ac.status.levels", level("speed", player, CheckType.SPEED),
					level("reach", player, CheckType.REACH), level("attack-rate", player, CheckType.ATTACK_RATE),
					level("killaura", player, CheckType.KILLAURA));
		}
	}

	private Placeholder level(String name, Player player, CheckType check) {
		return Placeholder.of(name, plugin.violations(player.getUniqueId(), check));
	}

	private void sendViolations(CommandSender sender, String[] args) {
		if (args.length < 2) {
			plugin.messages().send(sender, "ac.usage.main");
			return;
		}
		Player target = Bukkit.getPlayerExact(args[1]);
		if (target == null) {
			plugin.messages().send(sender, "ac.violations.unknown", Placeholder.of("name", args[1]));
			return;
		}
		int limit = DEFAULT_LIMIT;
		if (args.length >= 3) {
			try {
				limit = Math.min(MAX_LIMIT, Math.max(1, Integer.parseInt(args[2])));
			} catch (NumberFormatException exception) {
				limit = DEFAULT_LIMIT;
			}
		}
		List<Violation> recent = plugin.recentViolations(target.getUniqueId(), limit);
		if (recent.isEmpty()) {
			plugin.messages().send(sender, "ac.violations.empty", Placeholder.of("player", target.getName()));
			return;
		}
		plugin.messages().send(sender, "ac.violations.header", Placeholder.of("player", target.getName()));
		for (Violation violation : recent) {
			plugin.messages().send(sender, "ac.violations.line", Placeholder.of("check", violation.check().key()),
					Placeholder.of("detail", violation.detail()), Placeholder.of("level", violation.level()),
					Placeholder.of("time",
							TIME.format(Instant.ofEpochMilli(violation.timestamp()).atZone(ZoneId.systemDefault()))));
		}
	}

	private void reset(CommandSender sender, String[] args) {
		if (args.length < 2) {
			plugin.messages().send(sender, "ac.usage.main");
			return;
		}
		Player target = Bukkit.getPlayerExact(args[1]);
		if (target == null) {
			plugin.messages().send(sender, "ac.violations.unknown", Placeholder.of("name", args[1]));
			return;
		}
		plugin.resetViolations(target.getUniqueId());
		plugin.messages().send(sender, "ac.reset.done", Placeholder.of("player", target.getName()));
	}

	private void toggleAlerts(CommandSender sender) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "ac.alerts.players-only");
			return;
		}
		boolean enabled = !plugin.alertsEnabled(player.getUniqueId());
		plugin.setAlertsEnabled(player.getUniqueId(), enabled);
		plugin.messages().send(sender, enabled ? "ac.alerts.enabled" : "ac.alerts.disabled");
	}

	private String state(CommandSender sender, boolean enabled) {
		return plugin.messages().raw(sender, enabled ? "ac.enabled" : "ac.disabled");
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length == 1) {
			String current = args[0].toLowerCase(Locale.ROOT);
			List<String> options = new ArrayList<>();
			if (sender.hasPermission("maliks.ac.command")) {
				options.add("status");
				options.add("violations");
			}
			if (sender.hasPermission("maliks.ac.admin")) {
				options.add("reset");
				options.add("reload");
			}
			if (sender instanceof Player) {
				options.add("alerts");
			}
			return options.stream().filter(option -> option.startsWith(current)).toList();
		}
		if (args.length == 2) {
			boolean listViolations = args[0].equalsIgnoreCase("violations")
					&& sender.hasPermission("maliks.ac.command");
			boolean resetPlayer = args[0].equalsIgnoreCase("reset") && sender.hasPermission("maliks.ac.admin");
			if (listViolations || resetPlayer) {
				String current = args[1].toLowerCase(Locale.ROOT);
				return Bukkit.getOnlinePlayers().stream().map(Player::getName)
						.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(current)).toList();
			}
		}
		return List.of();
	}
}
