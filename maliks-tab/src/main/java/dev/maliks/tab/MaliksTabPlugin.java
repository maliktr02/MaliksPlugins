package dev.maliks.tab;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.perms.PermsService;
import dev.maliks.tab.command.TabCommand;
import dev.maliks.tab.config.TabSettings;
import dev.maliks.tab.config.TabSettings.Section;
import dev.maliks.tab.listener.TabListener;
import dev.maliks.tab.name.GroupResolver;
import dev.maliks.tab.name.NameTags;
import dev.maliks.tab.text.TabPlaceholders;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksTab: animated header/footer and group prefixes/suffixes in the player
 * list, built entirely on public Paper and Bukkit APIs.
 *
 * <p>
 * The header and footer use Paper's player-list header/footer API and rotate
 * through MiniMessage frames. Prefixes and suffixes use scoreboard teams, so no
 * packets or reflection are involved and sidebar plugins keep working.
 */
public final class MaliksTabPlugin extends JavaPlugin {

	private MaliksAPI api;
	private TabSettings settings;
	private NameTags nameTags;
	private MaliksTask headerTask;
	private MaliksTask footerTask;
	private MaliksTask namesTask;
	private long headerStep;
	private long footerStep;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksTab cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = TabSettings.load(getConfig());
		api.messages().register(this);
		this.nameTags = new NameTags();

		getServer().getPluginManager().registerEvents(new TabListener(this), this);
		PluginCommand command = getCommand("tab");
		if (command != null) {
			TabCommand tabCommand = new TabCommand(this);
			command.setExecutor(tabCommand);
			command.setTabCompleter(tabCommand);
		} else {
			getLogger().warning("Command 'tab' is not declared in plugin.yml.");
		}

		startTasks();
		api.scheduler().runSyncLater(this::renderNow, 20L);
		getLogger().info(
				() -> "MaliksTab " + getPluginMeta().getVersion() + " enabled (header: " + settings.header().enabled()
						+ ", footer: " + settings.footer().enabled() + ", groups: " + settings.groups().size() + ")");
	}

	@Override
	public void onDisable() {
		cancelTasks();
		if (nameTags != null) {
			nameTags.clear();
		}
	}

	/** Reloads configuration and messages and refreshes every tab instantly. */
	public void reload() {
		reloadConfig();
		this.settings = TabSettings.load(getConfig());
		api.messages().reload();
		this.headerStep = 0;
		this.footerStep = 0;
		cancelTasks();
		startTasks();
		if (settings.namesEnabled()) {
			refreshNames();
		} else {
			nameTags.clear();
		}
		renderNow();
	}

	/** The Core API this module runs against. */
	public MaliksAPI api() {
		return api;
	}

	/** Called on join: send the current tab pair and assign the group. */
	public void onPlayerJoin(Player player) {
		api.scheduler().runSyncLater(() -> {
			if (player.isOnline()) {
				sendTab(player);
			}
		}, 1L);
		api.scheduler().runSyncLater(this::refreshNames, 20L);
	}

	/** Called on quit: drop the player's entries from every tracked board. */
	public void onPlayerQuit(String playerName) {
		nameTags.forget(playerName);
	}

	private void startTasks() {
		Section header = settings.header();
		if (header.enabled()) {
			headerTask = api.scheduler().runSyncTimer(() -> {
				headerStep++;
				broadcast();
			}, header.intervalTicks(), header.intervalTicks());
		}
		Section footer = settings.footer();
		if (footer.enabled()) {
			footerTask = api.scheduler().runSyncTimer(() -> {
				footerStep++;
				broadcast();
			}, footer.intervalTicks(), footer.intervalTicks());
		}
		if (settings.namesEnabled()) {
			namesTask = api.scheduler().runSyncTimer(this::refreshNames, settings.namesRefreshTicks(),
					settings.namesRefreshTicks());
		}
	}

	private void cancelTasks() {
		if (headerTask != null) {
			headerTask.cancel();
			headerTask = null;
		}
		if (footerTask != null) {
			footerTask.cancel();
			footerTask = null;
		}
		if (namesTask != null) {
			namesTask.cancel();
			namesTask = null;
		}
	}

	private void broadcast() {
		for (Player player : Bukkit.getOnlinePlayers()) {
			sendTab(player);
		}
	}

	private void renderNow() {
		broadcast();
		if (settings.namesEnabled()) {
			refreshNames();
		}
	}

	private void sendTab(Player player) {
		Component header = renderSection(settings.header(), headerStep, player);
		Component footer = renderSection(settings.footer(), footerStep, player);
		player.sendPlayerListHeaderAndFooter(header, footer);
	}

	private Component renderSection(Section section, long step, Player player) {
		if (!section.enabled()) {
			return Component.empty();
		}
		String frame = TabPlaceholders.apply(section.frameAt(step), values(player));
		return api.messages().parse(frame);
	}

	private Map<String, String> values(Player player) {
		Map<String, String> values = new HashMap<>();
		values.put("players", String.valueOf(Bukkit.getOnlinePlayers().size()));
		values.put("max_players", String.valueOf(Bukkit.getServer().getMaxPlayers()));
		values.put("ping", String.valueOf(player.getPing()));
		values.put("world", player.getWorld().getName());
		values.put("tps", String.format(Locale.US, "%.1f", Bukkit.getServer().getTPS()));
		return values;
	}

	private void refreshNames() {
		if (!settings.namesEnabled()) {
			return;
		}
		try {
			GroupResolver resolver = new GroupResolver(settings.groups());
			PermsService perms = api.services().find(PermsService.class).orElse(null);
			nameTags.refresh(List.copyOf(Bukkit.getOnlinePlayers()), player -> {
				String primaryGroup = perms == null ? null : perms.primaryGroup(player.getUniqueId());
				return resolver.resolve(player.getUniqueId(), player::hasPermission, primaryGroup);
			}, api.messages()::parse, settings.groups());
		} catch (RuntimeException exception) {
			getLogger().warning("Could not refresh tab groups: " + exception.getMessage());
		}
	}
}
