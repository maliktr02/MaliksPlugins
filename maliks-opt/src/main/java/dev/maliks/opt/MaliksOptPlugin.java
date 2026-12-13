package dev.maliks.opt;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.opt.api.OptService;
import dev.maliks.opt.command.OptCommand;
import dev.maliks.opt.config.OptSettings;
import dev.maliks.opt.hopper.HopperThrottleListener;
import dev.maliks.opt.limit.EntityLimiter;
import dev.maliks.opt.monitor.TickMonitor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksOpt: entity limits, hopper throttling and performance diagnostics.
 *
 * <p>
 * Uses the MaliksCore scheduler, messages and service registry. The module
 * works without a database; it never stores player data, so it only refuses to
 * start when MaliksCore itself is missing.
 */
public final class MaliksOptPlugin extends JavaPlugin implements OptService {

	private MaliksAPI api;
	private volatile OptSettings settings;
	private EntityLimiter entityLimiter;
	private HopperThrottleListener hopperListener;
	private volatile TickMonitor monitor;
	private MaliksScheduler.MaliksTask sampleTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksOpt cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = OptSettings.load(getConfig());
		api.messages().register(this);

		this.entityLimiter = new EntityLimiter(settings.entityLimits());
		getServer().getPluginManager().registerEvents(entityLimiter, this);
		restartCulling();

		this.hopperListener = new HopperThrottleListener(settings.hopperThrottle());
		getServer().getPluginManager().registerEvents(hopperListener, this);

		this.monitor = new TickMonitor(settings.monitor().windowSamples());
		long interval = settings.monitor().sampleIntervalTicks();
		this.sampleTask = api.scheduler().runSyncTimer(this::sampleTick, interval, interval);

		api.services().register(OptService.class, this);

		OptCommand command = new OptCommand(this);
		PluginCommand optCommand = getCommand("opt");
		if (optCommand == null) {
			getLogger().warning("Command 'opt' is not declared in plugin.yml.");
		} else {
			optCommand.setExecutor(command);
			optCommand.setTabCompleter(command);
		}

		getLogger().info(() -> "MaliksOpt " + getPluginMeta().getVersion() + " enabled (entity limits: "
				+ (settings.entityLimits().enabled() ? "on" : "off") + ", hopper throttle: "
				+ settings.hopperThrottle().intervalTicks() + " ticks)");
	}

	@Override
	public void onDisable() {
		if (sampleTask != null) {
			sampleTask.cancel();
			sampleTask = null;
		}
		if (entityLimiter != null) {
			entityLimiter.stop();
		}
		if (hopperListener != null) {
			hopperListener.clear();
		}
		if (api != null) {
			api.services().unregister(OptService.class);
		}
	}

	/** Reloads configuration, limits, the hopper throttle and messages. */
	public void reload() {
		reloadConfig();
		this.settings = OptSettings.load(getConfig());
		entityLimiter.reload(settings.entityLimits());
		restartCulling();
		hopperListener.reload(settings.hopperThrottle());
		this.monitor = new TickMonitor(settings.monitor().windowSamples());
		api.messages().reload();
	}

	private void sampleTick() {
		monitor.sample(Bukkit.getServer().getTPS(), Bukkit.getServer().getAverageTickTime());
	}

	/**
	 * Starts the cull task on Paper. On Folia the task is skipped because it walks
	 * every loaded chunk, which is not allowed from the global region thread.
	 */
	private void restartCulling() {
		if (api.scheduler().isFolia()) {
			entityLimiter.stop();
			if (settings.entityLimits().cullEnabled()) {
				getLogger().warning("Culling is not available on Folia; per-chunk spawn limits stay active.");
			}
			return;
		}
		entityLimiter.restartCulling(api.scheduler());
	}

	/** Is the server Folia? */
	public boolean isFolia() {
		return api.scheduler().isFolia();
	}

	/** Seconds covered by the current MSPT window, for the status output. */
	public long monitorWindowSeconds() {
		int samples = Math.max(1, monitor.samples());
		long ticks = (long) samples * settings.monitor().sampleIntervalTicks();
		return Math.max(1L, ticks / 20L);
	}

	@Override
	public double[] tps() {
		return monitor.tps();
	}

	@Override
	public double averageMspt() {
		return monitor.averageMspt();
	}

	@Override
	public double peakMspt() {
		return monitor.peakMspt();
	}

	@Override
	public long blockedSpawns() {
		return entityLimiter.blockedSpawns();
	}

	@Override
	public long throttledHopperTransfers() {
		return hopperListener.throttledTransfers();
	}

	@Override
	public int trackedHoppers() {
		return hopperListener.trackedHoppers();
	}

	@Override
	public boolean entityLimitsEnabled() {
		return settings.entityLimits().enabled();
	}

	@Override
	public boolean hopperThrottleEnabled() {
		return settings.hopperThrottle().enabled();
	}

	@Override
	public long loadedEntities() {
		if (isFolia()) {
			return 0L;
		}
		long total = 0;
		for (World world : Bukkit.getWorlds()) {
			total += world.getEntities().size();
		}
		return total;
	}

	@Override
	public long loadedChunks() {
		if (isFolia()) {
			return 0L;
		}
		long total = 0;
		for (World world : Bukkit.getWorlds()) {
			total += world.getLoadedChunks().length;
		}
		return total;
	}

	public OptSettings settings() {
		return settings;
	}

	public TickMonitor monitor() {
		return monitor;
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
