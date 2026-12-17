package dev.maliks.audit.command;

import dev.maliks.api.Placeholder;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.MaliksAuditPlugin;
import dev.maliks.audit.config.AuditSettings;
import dev.maliks.audit.log.BlockChange;
import dev.maliks.audit.util.Timestamps;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * {@code /audit <player> [type] [limit]} and {@code /audit block <x> <y> <z>}.
 */
public final class AuditCommand implements CommandExecutor, TabCompleter {

	private final MaliksAuditPlugin plugin;

	public AuditCommand(MaliksAuditPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "audit.usage");
			return true;
		}
		if (args[0].equalsIgnoreCase("block")) {
			return handleBlock(sender, args);
		}
		return handlePlayer(sender, args);
	}

	private boolean handleBlock(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "audit.player-only");
			return true;
		}
		if (args.length != 4) {
			plugin.messages().send(sender, "audit.usage");
			return true;
		}
		int x;
		int y;
		int z;
		try {
			x = Integer.parseInt(args[1]);
			y = Integer.parseInt(args[2]);
			z = Integer.parseInt(args[3]);
		} catch (NumberFormatException exception) {
			plugin.messages().send(sender, "audit.usage");
			return true;
		}
		Location location = player.getLocation();
		String world = location.getWorld().getName();
		CompletableFuture<List<BlockChange>> future = plugin.repository().blockHistory(world, x, y, z,
				plugin.settings().blockHistoryLimit());
		plugin.complete(future, sender, "audit.failed", changes -> {
			plugin.messages().send(sender, "audit.block-header", Placeholder.of("world", world), Placeholder.of("x", x),
					Placeholder.of("y", y), Placeholder.of("z", z));
			if (changes.isEmpty()) {
				plugin.messages().send(sender, "audit.block-empty");
				return;
			}
			for (BlockChange change : changes) {
				plugin.messages().send(sender, "audit.block-entry",
						Placeholder.of("time", Timestamps.format(change.createdAt())),
						Placeholder.of("action", change.action()), Placeholder.of("material", change.material()),
						Placeholder.of("player", change.playerName()));
			}
		});
		return true;
	}

	private boolean handlePlayer(CommandSender sender, String[] args) {
		String name = args[0];
		Set<AuditType> types = EnumSet.noneOf(AuditType.class);
		String filter = "all";
		int index = 1;
		if (args.length > 1 && !args[1].equalsIgnoreCase("all")) {
			AuditType type = AuditSettings.type(args[1]);
			if (type == null) {
				plugin.messages().send(sender, "audit.unknown-type", Placeholder.of("type", args[1]),
						Placeholder.of("types", String.join(", ", AuditSettings.keys())));
				return true;
			}
			types.add(type);
			filter = AuditSettings.key(type);
			index = 2;
		} else if (args.length > 1) {
			index = 2;
		}
		int limit = plugin.settings().defaultLimit();
		if (args.length > index) {
			try {
				limit = Integer.parseInt(args[index]);
			} catch (NumberFormatException exception) {
				limit = -1;
			}
			if (limit < 1 || limit > plugin.settings().maxLimit()) {
				plugin.messages().send(sender, "audit.invalid-limit",
						Placeholder.of("max", plugin.settings().maxLimit()));
				return true;
			}
		}
		UUID uuid = resolveUuid(name);
		String filterLabel = filter;
		CompletableFuture<List<AuditEvent>> future = plugin.repository().events(name, uuid, types, limit);
		plugin.complete(future, sender, "audit.failed", events -> {
			plugin.messages().send(sender, "audit.history-header", Placeholder.of("player", name),
					Placeholder.of("filter", filterLabel));
			if (events.isEmpty()) {
				plugin.messages().send(sender, "audit.history-empty", Placeholder.of("player", name));
				return;
			}
			for (AuditEvent event : events) {
				plugin.messages().send(sender, "audit.history-entry",
						Placeholder.of("time", Timestamps.format(event.createdAt())),
						Placeholder.of("type", AuditSettings.key(event.type())),
						Placeholder.of("action", event.action()),
						Placeholder.of("actor", event.actorName() == null ? "system" : event.actorName()),
						Placeholder.of("target", event.target() == null ? "" : event.target()),
						Placeholder.of("details", event.details() == null ? "" : event.details()));
			}
		});
		return true;
	}

	/**
	 * The id of a known player, so renamed accounts still match; {@code null}
	 * otherwise.
	 */
	private static UUID resolveUuid(String name) {
		Player online = Bukkit.getPlayerExact(name);
		if (online != null) {
			return online.getUniqueId();
		}
		for (Player player : Bukkit.getOnlinePlayers()) {
			if (player.getName().equalsIgnoreCase(name)) {
				return player.getUniqueId();
			}
		}
		return null;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			List<String> options = new ArrayList<>();
			options.add("block");
			for (Player player : Bukkit.getOnlinePlayers()) {
				options.add(player.getName());
			}
			return filter(options, args[0]);
		}
		if (args.length == 2 && !args[0].equalsIgnoreCase("block")) {
			List<String> options = new ArrayList<>();
			options.add("all");
			options.addAll(AuditSettings.keys());
			return filter(options, args[1]);
		}
		if (args.length == 3 && !args[0].equalsIgnoreCase("block")) {
			return filter(List.of("10", "20", "50", "100"), args[2]);
		}
		return List.of();
	}

	private static List<String> filter(List<String> options, String prefix) {
		String lower = prefix.toLowerCase(Locale.ROOT);
		return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
	}
}
