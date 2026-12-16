package dev.maliks.perms.command;

import dev.maliks.api.Placeholder;
import dev.maliks.perms.MaliksPermsPlugin;
import dev.maliks.perms.engine.GroupEntry;
import dev.maliks.perms.engine.StoredNode;
import dev.maliks.perms.engine.TrackEntry;
import dev.maliks.perms.engine.UserEntry;
import dev.maliks.perms.importer.ImportData;
import dev.maliks.perms.importer.LuckPermsImporter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /perms} administration command. */
public final class PermsCommand implements CommandExecutor, TabCompleter {

	private static final String PERMISSION = "maliks.perms.admin";
	private static final List<String> ROOT = List.of("user", "group", "track", "list", "import", "reload");
	private static final List<String> GROUP_ACTIONS = List.of("info", "create", "delete", "setweight", "setprefix",
			"setsuffix", "add", "remove", "inherit", "uninherit");
	private static final List<String> USER_ACTIONS = List.of("info", "set", "unset", "addgroup", "removegroup",
			"setprimary", "promote", "demote");
	private static final List<String> TRACK_ACTIONS = List.of("list", "create", "delete", "add", "remove");

	private final MaliksPermsPlugin plugin;

	public PermsCommand(MaliksPermsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission(PERMISSION)) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length == 0) {
			usage(sender);
			return true;
		}
		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "group" -> group(sender, args);
			case "user" -> user(sender, args);
			case "track" -> track(sender, args);
			case "list" -> list(sender);
			case "import" -> importLuckPerms(sender, args);
			case "reload" -> reload(sender);
			default -> usage(sender);
		}
		return true;
	}

	// ------------------------------------------------------------------
	// group
	// ------------------------------------------------------------------

	private void group(CommandSender sender, String[] args) {
		if (args.length < 2) {
			usage(sender);
			return;
		}
		String action = args[1].toLowerCase(Locale.ROOT);
		if (action.equals("create")) {
			if (args.length < 3) {
				usage(sender);
				return;
			}
			String name = normalizeGroup(args[2]);
			if (name.isEmpty()) {
				usage(sender);
				return;
			}
			respondBoolean(sender, plugin.engine().createGroup(name), "perms.entry.created", "perms.entry.exists",
					Placeholder.of("type", "Group"), Placeholder.of("name", name));
			return;
		}
		if (args.length < 3) {
			usage(sender);
			return;
		}
		String name = normalizeGroup(args[2]);
		switch (action) {
			case "delete" -> respondBoolean(sender, plugin.engine().deleteGroup(name), "perms.entry.deleted",
					"perms.entry.missing", placeholderEntry("Group", name));
			case "info" -> groupInfo(sender, name);
			case "setweight" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				Integer weight = parseInt(sender, args[3]);
				if (weight == null) {
					return;
				}
				respondBoolean(sender, plugin.engine().setGroupWeight(name, weight), "perms.group.updated",
						"perms.entry.missing", Placeholder.of("group", name));
			}
			case "setprefix" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String prefix = join(args, 3);
				respondBoolean(sender, plugin.engine().setGroupPrefix(name, prefix), "perms.group.updated",
						"perms.entry.missing", Placeholder.of("group", name));
			}
			case "setsuffix" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String suffix = join(args, 3);
				respondBoolean(sender, plugin.engine().setGroupSuffix(name, suffix), "perms.group.updated",
						"perms.entry.missing", Placeholder.of("group", name));
			}
			case "add" -> {
				if (args.length < 5) {
					usage(sender);
					return;
				}
				Boolean value = parseBoolean(args[4]);
				if (value == null) {
					usage(sender);
					return;
				}
				Map<String, String> context = context(args.length >= 6 ? args[5] : null);
				String node = args[3];
				respondBoolean(sender, plugin.engine().setGroupNode(name, node, value, context, 0L), "perms.node.added",
						"perms.entry.missing", Placeholder.of("group", name), Placeholder.of("node", node),
						Placeholder.of("value", value));
			}
			case "remove" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				Map<String, String> context = context(args.length >= 5 ? args[4] : null);
				String node = args[3];
				respondBoolean(sender, plugin.engine().removeGroupNode(name, node, context), "perms.node.removed",
						"perms.entry.missing", Placeholder.of("group", name), Placeholder.of("node", node));
			}
			case "inherit" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String parent = normalizeGroup(args[3]);
				if (!plugin.engine().groupNames().contains(name) || !plugin.engine().groupNames().contains(parent)) {
					String missing = plugin.engine().groupNames().contains(name) ? parent : name;
					plugin.messages().send(sender, "perms.entry.missing", Placeholder.of("type", "Group"),
							Placeholder.of("name", missing));
					return;
				}
				respondBoolean(sender, plugin.engine().addInheritance(name, parent), "perms.group.inherited",
						"perms.group.cycle", Placeholder.of("group", name), Placeholder.of("parent", parent));
			}
			case "uninherit" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String parent = normalizeGroup(args[3]);
				respondBoolean(sender, plugin.engine().removeInheritance(name, parent), "perms.group.uninherited",
						"perms.entry.missing", Placeholder.of("group", name), Placeholder.of("parent", parent));
			}
			default -> usage(sender);
		}
	}

	private void groupInfo(CommandSender sender, String name) {
		Optional<GroupEntry> found = plugin.engine().groupEntry(name);
		if (found.isEmpty()) {
			plugin.messages().send(sender, "perms.entry.missing", Placeholder.of("type", "Group"),
					Placeholder.of("name", name));
			return;
		}
		GroupEntry group = found.get();
		plugin.messages().send(sender, "perms.group.info-header", Placeholder.of("group", group.name()),
				Placeholder.of("weight", group.weight()), Placeholder.of("prefix", orDash(group.prefix())),
				Placeholder.of("suffix", orDash(group.suffix())));
		if (group.parents().isEmpty() && group.nodes().isEmpty()) {
			plugin.messages().send(sender, "perms.group.info-empty");
			return;
		}
		for (String parent : group.parents().stream().sorted().toList()) {
			plugin.messages().send(sender, "perms.group.info-parent", Placeholder.of("parent", parent));
		}
		for (StoredNode node : group.nodes().stream().sorted(Comparator.comparing(StoredNode::key)).toList()) {
			plugin.messages().send(sender, "perms.node.line", Placeholder.of("node", node.key()),
					Placeholder.of("value", node.value()),
					Placeholder.of("context", node.context().isEmpty() ? "-" : node.contextString()));
		}
	}

	// ------------------------------------------------------------------
	// user
	// ------------------------------------------------------------------

	private void user(CommandSender sender, String[] args) {
		if (args.length < 3) {
			usage(sender);
			return;
		}
		OfflinePlayer target = resolvePlayer(args[2]);
		if (target == null) {
			plugin.messages().send(sender, "general.unknown-player", Placeholder.of("name", args[2]));
			return;
		}
		String playerName = target.getName() == null ? args[2] : target.getName();
		UUID uuid = target.getUniqueId();
		String action = args[1].toLowerCase(Locale.ROOT);

		if (action.equals("info")) {
			plugin.engine().ensureUser(uuid, playerName).thenRun(() -> displayUser(sender, uuid, playerName))
					.exceptionally(failure -> {
						fail(sender, "user info", failure);
						return null;
					});
			return;
		}

		switch (action) {
			case "set" -> {
				if (args.length < 5) {
					usage(sender);
					return;
				}
				Boolean value = parseBoolean(args[4]);
				if (value == null) {
					usage(sender);
					return;
				}
				Map<String, String> context = context(args.length >= 6 ? args[5] : null);
				String node = args[3];
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().setUserNode(uuid, node, value, context, 0L))
						.whenComplete((result, failure) -> respondResult(sender, "user set", result, failure,
								"perms.node.added", "perms.entry.missing", Placeholder.of("group", playerName),
								Placeholder.of("node", node), Placeholder.of("value", value)));
			}
			case "unset" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				Map<String, String> context = context(args.length >= 5 ? args[4] : null);
				String node = args[3];
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().removeUserNode(uuid, node, context))
						.whenComplete((result, failure) -> respondResult(sender, "user unset", result, failure,
								"perms.node.removed", "perms.entry.missing", Placeholder.of("group", playerName),
								Placeholder.of("node", node)));
			}
			case "addgroup" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String group = normalizeGroup(args[3]);
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().addUserGroup(uuid, group))
						.whenComplete((result, failure) -> respondResult(sender, "user addgroup", result, failure,
								"perms.user.added-group", "perms.entry.missing", Placeholder.of("player", playerName),
								Placeholder.of("group", group)));
			}
			case "removegroup" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String group = normalizeGroup(args[3]);
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().removeUserGroup(uuid, group))
						.whenComplete((result, failure) -> respondResult(sender, "user removegroup", result, failure,
								"perms.user.removed-group", "perms.entry.missing", Placeholder.of("player", playerName),
								Placeholder.of("group", group)));
			}
			case "setprimary" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String group = normalizeGroup(args[3]);
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().setPrimaryGroup(uuid, group))
						.whenComplete((result, failure) -> respondResult(sender, "user setprimary", result, failure,
								"perms.user.primary", "perms.entry.missing", Placeholder.of("player", playerName),
								Placeholder.of("group", group)));
			}
			case "promote" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String track = normalizeGroup(args[3]);
				plugin.engine().ensureUser(uuid, playerName)
						.thenCompose(ignored -> plugin.engine().promote(uuid, track))
						.whenComplete((result, failure) -> respondTrack(sender, "user promote", result, failure,
								"perms.user.promoted", playerName, track));
			}
			case "demote" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String track = normalizeGroup(args[3]);
				plugin.engine().ensureUser(uuid, playerName).thenCompose(ignored -> plugin.engine().demote(uuid, track))
						.whenComplete((result, failure) -> respondTrack(sender, "user demote", result, failure,
								"perms.user.demoted", playerName, track));
			}
			default -> usage(sender);
		}
	}

	private void displayUser(CommandSender sender, UUID uuid, String playerName) {
		plugin.scheduler().runSync(() -> {
			Optional<UserEntry> found = plugin.engine().userEntry(uuid);
			if (found.isEmpty()) {
				plugin.messages().send(sender, "general.unknown-player", Placeholder.of("name", playerName));
				return;
			}
			UserEntry user = found.get();
			plugin.messages().send(sender, "perms.user.info-header", Placeholder.of("player", playerName),
					Placeholder.of("group", plugin.engine().primaryGroup(uuid)));
			if (user.groups().isEmpty() && user.nodes().isEmpty()) {
				plugin.messages().send(sender, "perms.group.info-empty");
				return;
			}
			for (String group : user.groups().stream().sorted().toList()) {
				plugin.messages().send(sender, "perms.user.info-group", Placeholder.of("group", group));
			}
			for (StoredNode node : user.nodes().stream().sorted(Comparator.comparing(StoredNode::key)).toList()) {
				plugin.messages().send(sender, "perms.node.line", Placeholder.of("node", node.key()),
						Placeholder.of("value", node.value()),
						Placeholder.of("context", node.context().isEmpty() ? "-" : node.contextString()));
			}
		});
	}

	// ------------------------------------------------------------------
	// track
	// ------------------------------------------------------------------

	private void track(CommandSender sender, String[] args) {
		if (args.length < 2) {
			usage(sender);
			return;
		}
		String action = args[1].toLowerCase(Locale.ROOT);
		if (action.equals("list")) {
			if (args.length < 3) {
				usage(sender);
				return;
			}
			Optional<TrackEntry> found = plugin.engine().trackEntry(args[2]);
			if (found.isEmpty()) {
				plugin.messages().send(sender, "perms.entry.missing", Placeholder.of("type", "Track"),
						Placeholder.of("name", normalizeGroup(args[2])));
				return;
			}
			TrackEntry entry = found.get();
			plugin.messages().send(sender, "perms.track.list-header", Placeholder.of("track", entry.name()));
			if (entry.groups().isEmpty()) {
				plugin.messages().send(sender, "perms.track.empty");
				return;
			}
			for (String group : entry.groups()) {
				plugin.messages().send(sender, "perms.track.line", Placeholder.of("group", group));
			}
			return;
		}
		if (args.length < 3) {
			usage(sender);
			return;
		}
		String name = normalizeGroup(args[2]);
		switch (action) {
			case "create" -> respondBoolean(sender, plugin.engine().createTrack(name), "perms.entry.created",
					"perms.entry.exists", placeholderEntry("Track", name));
			case "delete" -> respondBoolean(sender, plugin.engine().deleteTrack(name), "perms.entry.deleted",
					"perms.entry.missing", placeholderEntry("Track", name));
			case "add" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String group = normalizeGroup(args[3]);
				respondBoolean(sender, plugin.engine().addTrackGroup(name, group), "perms.track.added",
						"perms.entry.missing", Placeholder.of("track", name), Placeholder.of("group", group));
			}
			case "remove" -> {
				if (args.length < 4) {
					usage(sender);
					return;
				}
				String group = normalizeGroup(args[3]);
				respondBoolean(sender, plugin.engine().removeTrackGroup(name, group), "perms.track.removed",
						"perms.entry.missing", Placeholder.of("track", name), Placeholder.of("group", group));
			}
			default -> usage(sender);
		}
	}

	// ------------------------------------------------------------------
	// list, import, reload
	// ------------------------------------------------------------------

	private void list(CommandSender sender) {
		List<String> names = new ArrayList<>(plugin.engine().groupNames());
		if (names.isEmpty()) {
			plugin.messages().send(sender, "perms.list.empty");
			return;
		}
		names.sort(String::compareTo);
		plugin.messages().send(sender, "perms.list.header");
		for (String name : names) {
			Optional<GroupEntry> entry = plugin.engine().groupEntry(name);
			if (entry.isEmpty()) {
				continue;
			}
			GroupEntry group = entry.get();
			plugin.messages().send(sender, "perms.list.line", Placeholder.of("group", group.name()),
					Placeholder.of("weight", group.weight()), Placeholder.of("prefix", orDash(group.prefix())),
					Placeholder.of("suffix", orDash(group.suffix())),
					Placeholder.of("parents", group.parents().size()));
		}
	}

	private void importLuckPerms(CommandSender sender, String[] args) {
		if (args.length < 2 || !args[1].equalsIgnoreCase("luckperms")) {
			usage(sender);
			return;
		}
		if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) {
			plugin.messages().send(sender, "perms.import.missing");
			return;
		}
		plugin.messages().send(sender, "perms.import.started");
		plugin.scheduler().runAsync(() -> {
			try {
				ImportData data = new LuckPermsImporter().read();
				plugin.engine().importData(data).join();
				plugin.scheduler().runSync(() -> plugin.messages().send(sender, "perms.import.done",
						Placeholder.of("groups", data.groups().size()), Placeholder.of("users", data.users().size())));
			} catch (Exception exception) {
				Throwable cause = exception instanceof CompletionException && exception.getCause() != null
						? exception.getCause()
						: exception;
				plugin.getLogger().log(Level.SEVERE, "LuckPerms import failed", cause);
				plugin.scheduler().runSync(() -> plugin.messages().send(sender, "perms.import.failed"));
			}
		});
	}

	private void reload(CommandSender sender) {
		plugin.reload().whenComplete((ignored, failure) -> plugin.scheduler().runSync(() -> {
			if (failure != null) {
				plugin.getLogger().log(Level.WARNING, "MaliksPerms reload failed", failure);
				plugin.messages().send(sender, "perms.failed");
			} else {
				plugin.messages().send(sender, "perms.reloaded");
			}
		}));
	}

	// ------------------------------------------------------------------
	// Response helpers
	// ------------------------------------------------------------------

	private void respondBoolean(CommandSender sender, CompletableFuture<Boolean> future, String successKey,
			String failureKey, Placeholder... placeholders) {
		future.whenComplete((result, failure) -> respondResult(sender, "command", result, failure, successKey,
				failureKey, placeholders));
	}

	private void respondResult(CommandSender sender, String action, Boolean result, Throwable failure,
			String successKey, String failureKey, Placeholder... placeholders) {
		plugin.scheduler().runSync(() -> {
			if (failure != null) {
				fail(sender, action, failure);
				return;
			}
			if (Boolean.FALSE.equals(result)) {
				plugin.messages().send(sender, failureKey, placeholders);
				return;
			}
			plugin.messages().send(sender, successKey, placeholders);
		});
	}

	private void respondTrack(CommandSender sender, String action, Optional<String> result, Throwable failure,
			String successKey, String playerName, String track) {
		plugin.scheduler().runSync(() -> {
			if (failure != null) {
				fail(sender, action, failure);
				return;
			}
			if (result == null || result.isEmpty()) {
				plugin.messages().send(sender, "perms.user.no-track", Placeholder.of("player", playerName),
						Placeholder.of("track", track));
				return;
			}
			plugin.messages().send(sender, successKey, Placeholder.of("player", playerName),
					Placeholder.of("group", result.get()), Placeholder.of("track", track));
		});
	}

	private void fail(CommandSender sender, String action, Throwable failure) {
		Throwable cause = failure instanceof CompletionException && failure.getCause() != null
				? failure.getCause()
				: failure;
		plugin.getLogger().log(Level.WARNING, "Perms " + action + " failed", cause);
		plugin.scheduler().runSync(() -> plugin.messages().send(sender, "perms.failed"));
	}

	// ------------------------------------------------------------------
	// Input helpers
	// ------------------------------------------------------------------

	private static OfflinePlayer resolvePlayer(String name) {
		Player online = Bukkit.getPlayerExact(name);
		if (online != null) {
			return online;
		}
		return Bukkit.getOfflinePlayerIfCached(name);
	}

	private static String normalizeGroup(String raw) {
		return dev.maliks.perms.config.PermsSettings.sanitizeGroup(raw);
	}

	private static Boolean parseBoolean(String raw) {
		if (raw == null) {
			return null;
		}
		return switch (raw.toLowerCase(Locale.ROOT)) {
			case "true", "allow", "yes", "1" -> Boolean.TRUE;
			case "false", "deny", "no", "0" -> Boolean.FALSE;
			default -> null;
		};
	}

	private static Integer parseInt(CommandSender sender, String raw) {
		try {
			return Integer.parseInt(raw.trim());
		} catch (NumberFormatException exception) {
			return null;
		}
	}

	private static Map<String, String> context(String world) {
		if (world == null || world.isBlank()) {
			return Map.of();
		}
		return Map.of("world", world.trim());
	}

	private static String join(String[] args, int from) {
		StringBuilder builder = new StringBuilder();
		for (int index = from; index < args.length; index++) {
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(args[index]);
		}
		return builder.toString();
	}

	private static Placeholder[] placeholderEntry(String type, String name) {
		return new Placeholder[]{Placeholder.of("type", type), Placeholder.of("name", name)};
	}

	private static String orDash(String value) {
		return value == null || value.isBlank() ? "-" : value;
	}

	private void usage(CommandSender sender) {
		plugin.messages().send(sender, "general.usage",
				Placeholder.of("usage", "/perms <user|group|track|list|import|reload> ..."));
	}

	// ------------------------------------------------------------------
	// Tab completion
	// ------------------------------------------------------------------

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (!sender.hasPermission(PERMISSION)) {
			return List.of();
		}
		String current = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
		if (args.length == 1) {
			return filter(ROOT, current);
		}
		String root = args[0].toLowerCase(Locale.ROOT);
		if (args.length == 2) {
			return switch (root) {
				case "group" -> filter(GROUP_ACTIONS, current);
				case "user" -> filter(USER_ACTIONS, current);
				case "track" -> filter(List.of("list", "create", "delete", "add", "remove"), current);
				case "import" -> filter(List.of("luckperms"), current);
				default -> List.of();
			};
		}
		if (args.length == 3) {
			if (root.equals("group") || root.equals("user") || root.equals("import")) {
				return List.of();
			}
			if (root.equals("track")) {
				if (args[1].equalsIgnoreCase("create")) {
					return List.of();
				}
				return filter(plugin.engine().snapshot().tracks().keySet(), current);
			}
			return List.of();
		}
		if (root.equals("group")) {
			String action = args[1].toLowerCase(Locale.ROOT);
			if (args.length == 4) {
				if (action.equals("inherit") || action.equals("uninherit")) {
					return filter(plugin.engine().groupNames(), current);
				}
				return List.of();
			}
			if (args.length == 5 && action.equals("add")) {
				return filter(List.of("true", "false"), current);
			}
			if (args.length == 5 && action.equals("remove")) {
				return List.of();
			}
			return List.of();
		}
		if (root.equals("user")) {
			String action = args[1].toLowerCase(Locale.ROOT);
			if (args.length == 4) {
				return switch (action) {
					case "addgroup", "removegroup", "setprimary" -> filter(plugin.engine().groupNames(), current);
					case "promote", "demote" -> filter(plugin.engine().snapshot().tracks().keySet(), current);
					default -> List.of();
				};
			}
			if (args.length == 5 && action.equals("set")) {
				return filter(List.of("true", "false"), current);
			}
			return List.of();
		}
		if (root.equals("track") && args.length == 4) {
			String action = args[1].toLowerCase(Locale.ROOT);
			if (action.equals("add") || action.equals("remove")) {
				return filter(plugin.engine().groupNames(), current);
			}
		}
		return List.of();
	}

	private static List<String> filter(Iterable<String> options, String prefix) {
		List<String> result = new ArrayList<>();
		for (String option : options) {
			if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
				result.add(option);
			}
		}
		result.sort(String::compareTo);
		return result;
	}
}
