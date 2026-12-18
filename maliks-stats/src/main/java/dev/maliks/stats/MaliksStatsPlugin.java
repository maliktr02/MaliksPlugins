package dev.maliks.stats;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.stats.StatsService;
import dev.maliks.stats.config.StatsSettings;
import dev.maliks.stats.placeholder.StatsPlaceholderExpansion;
import dev.maliks.stats.storage.StatsRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksStats: activity counters, leaderboards and placeholders.
 *
 * <p>
 * The module is the suite's single activity listener. Increments are buffered
 * in memory and flushed to {@code stats_counters} in batches; every window
 * (lifetime, day, week, month) is a row, so a leaderboard is one indexed query
 * and period rotation needs no scheduled job. Other modules read through the
 * Core {@link StatsService} contract and get zero-answer no-ops when this jar
 * is absent.
 */
public final class MaliksStatsPlugin extends JavaPlugin {

	private MaliksAPI api;
	private StatsSettings settings;
	private StatsRepository repository;
	private StatsEngine engine;
	private MaliksTask flushTask;
	private MaliksTask playtimeTask;
	private MaliksTask retentionTask;
	private volatile List<String> knownCounters = List.of();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksStats cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = StatsSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("stats", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the stats schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new StatsRepository(api.storage());
		this.engine = new StatsEngine(repository, LocalDate::now,
				failure -> getLogger().log(Level.WARNING, "Stats storage failed", failure),
				event -> api.events().publish(event));
		api.services().register(StatsService.class, engine);

		getServer().getPluginManager().registerEvents(new StatsListener(this), this);
		registerCommands();
		scheduleTasks();
		hookPlaceholderApi();

		getLogger().info(() -> "MaliksStats " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		if (flushTask != null) {
			flushTask.cancel();
		}
		if (playtimeTask != null) {
			playtimeTask.cancel();
		}
		if (retentionTask != null) {
			retentionTask.cancel();
		}
		if (engine != null) {
			try {
				engine.flush().join();
			} catch (RuntimeException exception) {
				getLogger().log(Level.WARNING, "The final stats flush failed", exception);
			}
			api.services().unregister(StatsService.class);
		}
	}

	/** Reloads configuration and messages; toggles apply to the next event. */
	public void reload() {
		reloadConfig();
		this.settings = StatsSettings.load(getConfig());
		api.messages().reload();
	}

	// ------------------------------------------------------------------ tasks

	private void scheduleTasks() {
		long flushSeconds = settings.flushSeconds();
		this.flushTask = api.scheduler().runAsyncTimer(engine::flush, flushSeconds, flushSeconds, TimeUnit.SECONDS);

		long tickSeconds = settings.playtimeTickSeconds();
		this.playtimeTask = api.scheduler().runSyncTimer(this::tickPlaytime, tickSeconds * 20, tickSeconds * 20);

		this.retentionTask = api.scheduler().runAsyncTimer(() -> engine.purgeExpired(settings.retentionDays()), 5,
				24 * 60, TimeUnit.MINUTES);

		// Counter names for tab completion, refreshed off-thread.
		api.scheduler().runAsyncTimer(this::refreshCounters, 1, 5, TimeUnit.MINUTES);
		refreshCounters();
	}

	private void tickPlaytime() {
		if (!settings.playtime()) {
			return;
		}
		long delta = settings.playtimeTickSeconds();
		for (Player player : Bukkit.getOnlinePlayers()) {
			if (!engine.isPlaytimePaused(player.getUniqueId())) {
				engine.increment(player.getUniqueId(), CounterIds.PLAYTIME, delta);
			}
		}
	}

	private void refreshCounters() {
		engine.distinctCounters(200).thenAccept(counters -> this.knownCounters = List.copyOf(counters))
				.exceptionally(failure -> null);
	}

	// ------------------------------------------------------------------ wiring

	private void registerCommands() {
		PluginCommand stats = getCommand("stats");
		if (stats != null) {
			StatsCommand executor = new StatsCommand(this);
			stats.setExecutor(executor);
			stats.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'stats' is not declared in plugin.yml.");
		}
		PluginCommand admin = getCommand("statsadmin");
		if (admin != null) {
			StatsAdminCommand executor = new StatsAdminCommand(this);
			admin.setExecutor(executor);
			admin.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'statsadmin' is not declared in plugin.yml.");
		}
	}

	private void hookPlaceholderApi() {
		if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
			return;
		}
		StatsPlaceholderExpansion expansion = new StatsPlaceholderExpansion(this);
		if (expansion.register()) {
			getLogger().info("Registered the PlaceholderAPI expansion (%maliksstats_*%).");
		}
	}

	// ----------------------------------------------------------------- access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public StatsSettings settings() {
		return settings;
	}

	public StatsRepository repository() {
		return repository;
	}

	public StatsEngine engine() {
		return engine;
	}

	/** Counter ids for tab completion; refreshed periodically, never blocking. */
	public List<String> knownCounters() {
		return knownCounters;
	}
}
