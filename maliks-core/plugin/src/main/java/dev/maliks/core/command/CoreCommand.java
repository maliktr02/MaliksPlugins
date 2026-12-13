package dev.maliks.core.command;

import dev.maliks.api.Placeholder;
import dev.maliks.core.MaliksCorePlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** {@code /maliks} administration command. */
public final class CoreCommand implements CommandExecutor, TabCompleter {

	private static final List<String> SUBCOMMANDS = List.of("version", "modules", "doctor", "reload");

	private final MaliksCorePlugin plugin;

	public CoreCommand(MaliksCorePlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!sender.hasPermission("maliks.core.admin")) {
			plugin.messages().send(sender, "general.no-permission");
			return true;
		}
		if (args.length == 0) {
			version(sender);
			return true;
		}

		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "version" -> version(sender);
			case "modules" -> modules(sender);
			case "doctor" -> doctor(sender);
			case "reload" -> reload(sender);
			default -> plugin.messages().send(sender, "general.usage",
					Placeholder.of("usage", "/maliks <version|modules|doctor|reload>"));
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
			String @NotNull [] args) {
		if (args.length != 1 || !sender.hasPermission("maliks.core.admin")) {
			return List.of();
		}
		String current = args[0].toLowerCase(Locale.ROOT);
		return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(current)).toList();
	}

	private void version(CommandSender sender) {
		plugin.messages().send(sender, "core.version", Placeholder.of("version", plugin.api().version()));
	}

	private void modules(CommandSender sender) {
		List<Plugin> modules = maliksModules();
		if (modules.isEmpty()) {
			plugin.messages().send(sender, "core.modules-empty");
			return;
		}
		plugin.messages().send(sender, "core.modules-header");
		for (Plugin module : modules) {
			String stateKey = module.isEnabled() ? "core.state-enabled" : "core.state-disabled";
			sender.sendMessage(
					plugin.messages().get(sender, "core.module-line", Placeholder.of("name", module.getName()),
							Placeholder.of("version", module.getPluginMeta().getVersion()),
							Placeholder.of("state", stripTags(plugin.messages().raw(sender, stateKey)))));
		}
	}

	private void doctor(CommandSender sender) {
		plugin.messages().send(sender, "core.doctor-header");
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[]{label(sender, "core.doctor-label-server"),
				Bukkit.getName() + " " + Bukkit.getMinecraftVersion()});
		rows.add(new String[]{label(sender, "core.doctor-label-java"), System.getProperty("java.version")});
		rows.add(new String[]{label(sender, "core.doctor-label-folia"), stripTags(
				plugin.messages().raw(sender, plugin.scheduler().isFolia() ? "core.doctor-yes" : "core.doctor-no"))});
		rows.add(new String[]{label(sender, "core.doctor-label-storage"),
				plugin.storage().dialect() + " ("
						+ stripTags(plugin.messages().raw(sender,
								plugin.storage().isHealthy() ? "core.doctor-healthy" : "core.doctor-unhealthy"))
						+ ")"});
		rows.add(new String[]{label(sender, "core.doctor-label-tps"), formatTps()});
		rows.add(new String[]{label(sender, "core.doctor-label-players"),
				Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers()});
		rows.add(new String[]{label(sender, "core.doctor-label-memory"), memoryUsage()});
		rows.add(new String[]{label(sender, "core.doctor-label-modules"), String.valueOf(maliksModules().size())});

		for (String[] row : rows) {
			sender.sendMessage(plugin.messages().get(sender, "core.doctor-line", Placeholder.of("key", row[0]),
					Placeholder.of("value", row[1])));
		}
	}

	private void reload(CommandSender sender) {
		plugin.reloadEcosystem();
		plugin.messages().send(sender, "general.reloaded");
	}

	private String label(CommandSender sender, String key) {
		return stripTags(plugin.messages().raw(sender, key));
	}

	private List<Plugin> maliksModules() {
		List<Plugin> modules = new ArrayList<>();
		for (Plugin candidate : Bukkit.getPluginManager().getPlugins()) {
			if (candidate.getName().startsWith("Maliks") && !candidate.equals(plugin)) {
				modules.add(candidate);
			}
		}
		modules.sort(java.util.Comparator.comparing(Plugin::getName));
		return modules;
	}

	private static String stripTags(String miniMessage) {
		return miniMessage.replaceAll("<[^<>]+>", "");
	}

	private static String formatTps() {
		double[] tps = Bukkit.getTPS();
		return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", tps[0], tps[1], tps[2]);
	}

	private static String memoryUsage() {
		Runtime runtime = Runtime.getRuntime();
		long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
		long total = runtime.totalMemory() / (1024 * 1024);
		return used + " / " + total + " MB";
	}
}
