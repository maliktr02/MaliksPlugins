package dev.maliks.scoreboard;

import dev.maliks.scoreboard.command.ScoreboardCommand;
import dev.maliks.scoreboard.config.ScoreboardSettings;
import dev.maliks.scoreboard.economy.EconomyBridge;
import dev.maliks.scoreboard.economy.VaultEconomyBridge;
import dev.maliks.scoreboard.listener.ScoreboardListener;
import dev.maliks.scoreboard.sidebar.SidebarService;
import dev.maliks.scoreboard.values.ValueSource;
import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.perms.PermsService;
import dev.maliks.api.stats.StatsService;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksScoreboard: animated per-player sidebars with per-group layouts.
 *
 * <p>
 * Sidebars are plain Bukkit scoreboards on personal boards, so no packets and
 * no NMS are involved and MaliksTab's team-based prefixes keep working: its
 * refresh recreates the teams on whatever board a player currently views.
 * Values that need I/O (balances, statistics) are fetched asynchronously and
 * painted from the last completed snapshot.
 */
public final class MaliksScoreboardPlugin extends JavaPlugin {

	private MaliksAPI api;
	private ScoreboardSettings settings;
	private ValueSource values;
	private SidebarService sidebar;
	private PermsService perms;
	private MaliksTask refreshTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksScoreboard cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = ScoreboardSettings.load(getConfig());
		api.messages().register(this);
		if (settings.truncated()) {
			getLogger().warning("A configured layout has more than " + ScoreboardSettings.MAX_LINES
					+ " lines; the extras are ignored.");
		}

		EconomyBridge economy = hookEconomy();
		StatsService stats = StatsService.findOrNoop(api.services());
		this.perms = api.services().find(PermsService.class).orElse(null);
		this.values = new ValueSource(stats, economy);
		this.sidebar = new SidebarService(this);

		getServer().getPluginManager().registerEvents(new ScoreboardListener(this), this);
		registerCommands();
		sidebar.reloadAll();
		startTask();

		getLogger().info(() -> "MaliksScoreboard " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		stopTask();
		if (sidebar != null) {
			sidebar.disable();
		}
	}

	/** Reloads configuration and messages and repaints every sidebar. */
	public void reload() {
		reloadConfig();
		this.settings = ScoreboardSettings.load(getConfig());
		api.messages().reload();
		this.perms = api.services().find(PermsService.class).orElse(null);
		stopTask();
		startTask();
		sidebar.reloadAll();
	}

	private EconomyBridge hookEconomy() {
		if (getServer().getPluginManager().getPlugin("Vault") == null) {
			return EconomyBridge.none();
		}
		try {
			return new VaultEconomyBridge();
		} catch (NoClassDefFoundError | RuntimeException missing) {
			getLogger().log(Level.FINE, "Vault classes unavailable", missing);
			return EconomyBridge.none();
		}
	}

	private void startTask() {
		if (!settings.enabled()) {
			return;
		}
		this.refreshTask = api.scheduler().runSyncTimer(sidebar::refreshAll, settings.refreshTicks(),
				settings.refreshTicks());
	}

	private void stopTask() {
		if (refreshTask != null) {
			refreshTask.cancel();
			refreshTask = null;
		}
	}

	private void registerCommands() {
		PluginCommand scoreboard = getCommand("scoreboard");
		if (scoreboard != null) {
			ScoreboardCommand executor = new ScoreboardCommand(this);
			scoreboard.setExecutor(executor);
			scoreboard.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'scoreboard' is not declared in plugin.yml.");
		}
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public ScoreboardSettings settings() {
		return settings;
	}

	public ValueSource values() {
		return values;
	}

	public SidebarService sidebar() {
		return sidebar;
	}

	/** The MaliksPerms link, or {@code null} when the module is absent. */
	public PermsService perms() {
		return perms;
	}

	/** Renders a trusted MiniMessage string (layout lines, titles). */
	public Component parseMini(String miniMessage) {
		return api.messages().parse(miniMessage);
	}
}
