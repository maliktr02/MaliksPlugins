package dev.maliks.opt.command;

import dev.maliks.api.Placeholder;
import dev.maliks.opt.MaliksOptPlugin;
import dev.maliks.opt.monitor.TickMonitor;
import dev.maliks.opt.util.OptFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

/** {@code /opt status|chunks|reload}. */
public final class OptCommand implements TabExecutor {

	private static final int CHUNK_LIMIT = 10;

	private final MaliksOptPlugin plugin;

	public OptCommand(MaliksOptPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "opt.usage.main");
			return true;
		}
		String action = args[0].toLowerCase(Locale.ROOT);
		switch (action) {
			case "status" -> {
				if (!sender.hasPermission("maliks.opt.status")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				sendStatus(sender);
			}
			case "chunks" -> {
				if (!sender.hasPermission("maliks.opt.status")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				sendChunks(sender, args);
			}
			case "reload" -> {
				if (!sender.hasPermission("maliks.opt.admin")) {
					plugin.messages().send(sender, "general.no-permission");
					return true;
				}
				plugin.reload();
				plugin.messages().send(sender, "general.reloaded");
			}
			default -> plugin.messages().send(sender, "opt.usage.main");
		}
		return true;
	}

	private void sendStatus(CommandSender sender) {
		TickMonitor monitor = plugin.monitor();
		plugin.messages().send(sender, "opt.status.header");
		plugin.messages().send(sender, "opt.status.tps", Placeholder.of("tps", OptFormat.tps(monitor.tps())));
		plugin.messages().send(sender, "opt.status.mspt", Placeholder.of("mspt", OptFormat.mspt(monitor.averageMspt())),
				Placeholder.of("peak", OptFormat.mspt(monitor.peakMspt())),
				Placeholder.of("window", plugin.monitorWindowSeconds() + "s"));
		plugin.messages().send(sender, "opt.status.limits",
				Placeholder.of("state", state(sender, plugin.settings().entityLimits().enabled())),
				Placeholder.of("blocked", OptFormat.count(plugin.blockedSpawns())));
		plugin.messages().send(sender, "opt.status.hoppers",
				Placeholder.of("state", state(sender, plugin.settings().hopperThrottle().enabled())),
				Placeholder.of("throttled", OptFormat.count(plugin.throttledHopperTransfers())),
				Placeholder.of("tracked", OptFormat.count(plugin.trackedHoppers())));
		if (plugin.isFolia()) {
			plugin.messages().send(sender, "opt.folia-entities");
			return;
		}
		long entities = 0;
		long chunks = 0;
		for (World world : Bukkit.getWorlds()) {
			int worldEntities = world.getEntities().size();
			int worldChunks = world.getLoadedChunks().length;
			entities += worldEntities;
			chunks += worldChunks;
			plugin.messages().send(sender, "opt.status.world", Placeholder.of("world", world.getName()),
					Placeholder.of("entities", OptFormat.count(worldEntities)),
					Placeholder.of("chunks", OptFormat.count(worldChunks)));
		}
		plugin.messages().send(sender, "opt.status.total", Placeholder.of("entities", OptFormat.count(entities)),
				Placeholder.of("chunks", OptFormat.count(chunks)));
	}

	private void sendChunks(CommandSender sender, String[] args) {
		if (plugin.isFolia()) {
			plugin.messages().send(sender, "opt.folia-entities");
			return;
		}
		World world = null;
		if (args.length >= 2) {
			world = Bukkit.getWorld(args[1]);
			if (world == null) {
				plugin.messages().send(sender, "opt.unknown-world", Placeholder.of("name", args[1]));
				return;
			}
		}
		List<World> worlds = world == null ? Bukkit.getWorlds() : List.of(world);
		List<ChunkCount> top = new ArrayList<>();
		for (World current : worlds) {
			for (org.bukkit.Chunk chunk : current.getLoadedChunks()) {
				int count = chunk.getEntities().length;
				if (count > 0) {
					top.add(new ChunkCount(current, chunk.getX(), chunk.getZ(), count));
				}
			}
		}
		if (top.isEmpty()) {
			plugin.messages().send(sender, "opt.chunks.empty", Placeholder.of("world", worldLabel(sender, world)));
			return;
		}
		top.sort(Comparator.comparingInt(ChunkCount::count).reversed());
		plugin.messages().send(sender, "opt.chunks.header", Placeholder.of("world", worldLabel(sender, world)));
		int shown = 0;
		for (ChunkCount entry : top) {
			if (shown++ >= CHUNK_LIMIT) {
				break;
			}
			plugin.messages().send(sender, "opt.chunks.line", Placeholder.of("world", entry.world().getName()),
					Placeholder.of("x", entry.x()), Placeholder.of("z", entry.z()),
					Placeholder.of("count", OptFormat.count(entry.count())));
		}
	}

	private String state(CommandSender sender, boolean enabled) {
		return plugin.messages().raw(sender, enabled ? "opt.enabled" : "opt.disabled");
	}

	private String worldLabel(CommandSender sender, World world) {
		return world == null ? plugin.messages().raw(sender, "opt.chunks.all-worlds") : world.getName();
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length == 1) {
			String current = args[0].toLowerCase(Locale.ROOT);
			List<String> options = new ArrayList<>();
			if (sender.hasPermission("maliks.opt.status")) {
				options.add("status");
				options.add("chunks");
			}
			if (sender.hasPermission("maliks.opt.admin")) {
				options.add("reload");
			}
			return options.stream().filter(option -> option.startsWith(current)).toList();
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("chunks") && sender.hasPermission("maliks.opt.status")) {
			String current = args[1].toLowerCase(Locale.ROOT);
			return Bukkit.getWorlds().stream().map(World::getName)
					.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(current)).toList();
		}
		return List.of();
	}

	private record ChunkCount(World world, int x, int z, int count) {
	}
}
