package dev.maliks.npc;

import dev.maliks.api.Placeholder;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * {@code /npc} administration: create, remove, move, name, skin, action, list
 * and reload. Every subcommand needs {@code maliks.npc.admin}.
 */
public final class NpcCommand implements CommandExecutor, TabCompleter {

	private static final List<String> ACTIONS = List.of("none", "player", "console", "message");

	private final MaliksNpcPlugin plugin;

	public NpcCommand(MaliksNpcPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "npc.usage");
			return true;
		}
		String sub = args[0].toLowerCase(Locale.ROOT);
		switch (sub) {
			case "create" :
				create(sender, args);
				return true;
			case "remove" :
				remove(sender, args);
				return true;
			case "move" :
				move(sender, args);
				return true;
			case "setname" :
				setName(sender, args);
				return true;
			case "skin" :
				setSkin(sender, args);
				return true;
			case "action" :
				setAction(sender, args);
				return true;
			case "list" :
				list(sender);
				return true;
			case "reload" :
				plugin.reload();
				plugin.messages().send(sender, "npc.reloaded");
				return true;
			default :
				plugin.messages().send(sender, "npc.usage");
				return true;
		}
	}

	private void create(CommandSender sender, String[] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "npc.player-only");
			return;
		}
		if (args.length != 2) {
			plugin.messages().send(sender, "npc.usage");
			return;
		}
		String id = NpcDefinition.normalizeId(args[1]);
		if (!NpcDefinition.isValidId(id)) {
			plugin.messages().send(sender, "npc.invalid-id", Placeholder.of("id", args[1]));
			return;
		}
		if (plugin.npcs().definition(id) != null) {
			plugin.messages().send(sender, "npc.exists", Placeholder.of("id", id));
			return;
		}
		Location location = player.getLocation();
		NpcDefinition definition = new NpcDefinition(id, "<white>" + capitalize(id), null, NpcAction.NONE, null,
				location.getWorld().getName(), location.getX(), location.getY() + 1.1, location.getZ(),
				location.getYaw());
		plugin.npcs().create(definition);
		plugin.audit().record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "npc-create",
				player.getUniqueId(), player.getName(), id + " at " + describe(location)));
		plugin.messages().send(sender, "npc.created", Placeholder.of("id", id));
	}

	private void remove(CommandSender sender, String[] args) {
		NpcDefinition definition = require(sender, args, 2);
		if (definition == null) {
			return;
		}
		plugin.npcs().remove(definition.id());
		plugin.audit().record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "npc-remove",
				senderId(sender), sender.getName(), definition.id()));
		plugin.messages().send(sender, "npc.removed", Placeholder.of("id", definition.id()));
	}

	private void move(CommandSender sender, String[] args) {
		NpcDefinition definition = require(sender, args, 2);
		if (definition == null) {
			return;
		}
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "npc.player-only");
			return;
		}
		Location location = player.getLocation();
		plugin.npcs()
				.update(new NpcDefinition(definition.id(), definition.name(), definition.skin(), definition.action(),
						definition.data(), location.getWorld().getName(), location.getX(), location.getY() + 1.1,
						location.getZ(), location.getYaw()));
		plugin.messages().send(sender, "npc.moved", Placeholder.of("id", definition.id()));
	}

	private void setName(CommandSender sender, String[] args) {
		NpcDefinition definition = require(sender, args, 3);
		if (definition == null) {
			return;
		}
		String name = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
		plugin.npcs().update(rewrite(definition).name(name).build());
		plugin.messages().send(sender, "npc.name-set");
	}

	private void setSkin(CommandSender sender, String[] args) {
		NpcDefinition definition = require(sender, args, 2);
		if (definition == null) {
			return;
		}
		String skin = args.length >= 3 ? args[2] : null;
		if (skin == null || skin.equalsIgnoreCase("none")) {
			plugin.npcs().update(rewrite(definition).skin(null).build());
			plugin.messages().send(sender, "npc.skin-cleared");
			return;
		}
		if (skin.length() > 16) {
			plugin.messages().send(sender, "npc.invalid-id", Placeholder.of("id", skin));
			return;
		}
		plugin.npcs().update(rewrite(definition).skin(skin).build());
		plugin.messages().send(sender, "npc.skin-set", Placeholder.of("skin", skin));
	}

	private void setAction(CommandSender sender, String[] args) {
		NpcDefinition definition = require(sender, args, 3);
		if (definition == null) {
			return;
		}
		NpcAction action = NpcAction.parse(args[2]);
		if (action == null) {
			plugin.messages().send(sender, "npc.unknown-action", Placeholder.of("action", args[2]));
			return;
		}
		String data = null;
		if (action != NpcAction.NONE) {
			data = String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
			if (data.isBlank()) {
				plugin.messages().send(sender, "npc.usage");
				return;
			}
		}
		plugin.npcs().update(rewrite(definition).action(action).data(data).build());
		plugin.messages().send(sender, "npc.action-set", Placeholder.of("action", action.key()));
	}

	private void list(CommandSender sender) {
		if (plugin.npcs().all().isEmpty()) {
			plugin.messages().send(sender, "npc.no-npcs");
			return;
		}
		plugin.messages().send(sender, "npc.list", Placeholder.of("count", String.valueOf(plugin.npcs().all().size())));
		for (NpcDefinition definition : plugin.npcs().all()) {
			plugin.messages().send(sender, "npc.list-entry", Placeholder.of("id", definition.id()),
					Placeholder.of("world", definition.world()), Placeholder.of("action", definition.action().key()));
		}
	}

	private NpcDefinition require(CommandSender sender, String[] args, int minArgs) {
		if (args.length < minArgs) {
			plugin.messages().send(sender, "npc.usage");
			return null;
		}
		String id = NpcDefinition.normalizeId(args[1]);
		NpcDefinition definition = plugin.npcs().definition(id);
		if (definition == null) {
			plugin.messages().send(sender, "npc.not-found", Placeholder.of("id", args[1]));
		}
		return definition;
	}

	private static Builder rewrite(NpcDefinition definition) {
		return new Builder(definition);
	}

	/** Tiny copy builder so updates stay one readable expression. */
	private static final class Builder {

		private String id;
		private String name;
		private String skin;
		private NpcAction action;
		private String data;
		private String world;
		private double x;
		private double y;
		private double z;
		private double yaw;

		private Builder(NpcDefinition from) {
			id = from.id();
			name = from.name();
			skin = from.skin();
			action = from.action();
			data = from.data();
			world = from.world();
			x = from.x();
			y = from.y();
			z = from.z();
			yaw = from.yaw();
		}

		Builder name(String value) {
			name = value;
			return this;
		}

		Builder skin(String value) {
			skin = value;
			return this;
		}

		Builder action(NpcAction value) {
			action = value;
			return this;
		}

		Builder data(String value) {
			data = value;
			return this;
		}

		NpcDefinition build() {
			return new NpcDefinition(id, name, skin, action, data, world, x, y, z, yaw);
		}
	}

	private static java.util.UUID senderId(CommandSender sender) {
		return sender instanceof Player player ? player.getUniqueId() : null;
	}

	private static String capitalize(String value) {
		return Character.toUpperCase(value.charAt(0)) + value.substring(1);
	}

	private static String describe(Location location) {
		return location.getWorld().getName() + " " + location.getBlockX() + " " + location.getBlockY() + " "
				+ location.getBlockZ();
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			return filter(List.of("create", "remove", "move", "setname", "skin", "action", "list", "reload"), args[0]);
		}
		if (args.length == 2 && !args[0].equalsIgnoreCase("create") && !args[0].equalsIgnoreCase("reload")
				&& !args[0].equalsIgnoreCase("list")) {
			return filter(plugin.npcs().all().stream().map(NpcDefinition::id).collect(Collectors.toList()), args[1]);
		}
		if (args.length == 3 && args[0].equalsIgnoreCase("action")) {
			return filter(ACTIONS, args[2]);
		}
		return List.of();
	}

	private static List<String> filter(List<String> options, String prefix) {
		String lower = prefix.toLowerCase(Locale.ROOT);
		List<String> matches = new ArrayList<>();
		for (String option : options) {
			if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
				matches.add(option);
			}
		}
		return matches;
	}
}
