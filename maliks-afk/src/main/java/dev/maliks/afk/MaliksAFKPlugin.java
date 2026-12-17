package dev.maliks.afk;

import dev.maliks.afk.command.AfkCommand;
import dev.maliks.afk.config.AfkSettings;
import dev.maliks.afk.engine.AfkEngine;
import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.afk.AfkService;
import dev.maliks.api.stats.StatsService;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksAFK: idle detection for the suite.
 *
 * <p>
 * Transitions pause and resume the MaliksStats playtime clock through the Core
 * {@link StatsService} contract, publish the Core {@link AfkService} state for
 * other modules, and announce themselves with a broadcast and a sound. Nothing
 * moves the player and nothing touches the database; state is in memory and
 * rebuilds itself as players join.
 */
public final class MaliksAFKPlugin extends JavaPlugin {

	private MaliksAPI api;
	private AfkSettings settings;
	private AfkEngine engine;
	private StatsService stats;
	private volatile Sound sound;
	private MaliksTask checkTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksAFK cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = AfkSettings.load(getConfig());
		api.messages().register(this);

		this.stats = StatsService.findOrNoop(api.services());
		this.engine = new AfkEngine(this::bypasses, new Announcer());
		this.sound = resolveSound(settings.sound());
		api.services().register(AfkService.class, engine::isAfk);

		getServer().getPluginManager().registerEvents(new AfkListener(this), this);
		registerCommands();
		for (Player online : Bukkit.getOnlinePlayers()) {
			engine.track(online.getUniqueId(), System.currentTimeMillis());
		}
		startTask();

		getLogger().info(() -> "MaliksAFK " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		stopTask();
		if (engine != null) {
			for (UUID player : engine.awayPlayers()) {
				stats.setPlaytimePaused(player, false);
			}
		}
		if (api != null) {
			api.services().unregister(AfkService.class);
		}
	}

	/** Reloads configuration and messages; idle timers keep running. */
	public void reload() {
		reloadConfig();
		this.settings = AfkSettings.load(getConfig());
		api.messages().reload();
		this.sound = resolveSound(settings.sound());
		stopTask();
		startTask();
	}

	private void startTask() {
		this.checkTask = api.scheduler().runSyncTimer(
				() -> engine.tick(System.currentTimeMillis(), settings.timeoutMillis()), settings.checkIntervalTicks(),
				settings.checkIntervalTicks());
	}

	private void stopTask() {
		if (checkTask != null) {
			checkTask.cancel();
			checkTask = null;
		}
	}

	private void registerCommands() {
		PluginCommand afk = getCommand("afk");
		if (afk != null) {
			afk.setExecutor(new AfkCommand(this));
			afk.setTabCompleter(new AfkCommand(this));
		} else {
			getLogger().warning("Command 'afk' is not declared in plugin.yml.");
		}
	}

	// ----------------------------------------------------------------- engine

	private boolean bypasses(UUID player) {
		Player online = Bukkit.getPlayer(player);
		return online != null && online.hasPermission("maliks.afk.bypass");
	}

	/** Records input; an away player returns here. Safe from any thread. */
	public void activity(UUID player) {
		engine.activity(player, System.currentTimeMillis());
	}

	/** Called on quit; ends any pending away state quietly for the player. */
	public void forgetIdle(UUID player) {
		engine.forget(player, System.currentTimeMillis());
	}

	/** Manual /afk toggle; true when the player is now away. */
	public boolean toggle(UUID player) {
		return engine.toggle(player, System.currentTimeMillis());
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public AfkSettings settings() {
		return settings;
	}

	/** Renders a trusted MiniMessage string (broadcasts). */
	public Component parseMini(String miniMessage) {
		return api.messages().parse(miniMessage);
	}

	Sound resolveSound(String id) {
		String key = id.toLowerCase(Locale.ROOT);
		if (!key.contains(":")) {
			key = "minecraft:" + key;
		}
		Sound resolved = Registry.SOUNDS.get(NamespacedKey.fromString(key));
		if (resolved == null) {
			getLogger().warning("Unknown AFK sound '" + id + "'; transitions stay silent.");
		}
		return resolved;
	}

	/** Applies broadcasts, sounds and the playtime clock to each transition. */
	private final class Announcer implements AfkEngine.Sink {

		@Override
		public void onEnter(UUID player) {
			apply(player, true);
		}

		@Override
		public void onExit(UUID player) {
			apply(player, false);
		}

		private void apply(UUID playerId, boolean away) {
			stats.setPlaytimePaused(playerId, away);
			Runnable announce = () -> announce(playerId, away);
			if (Bukkit.isPrimaryThread()) {
				announce.run();
			} else {
				api.scheduler().runSync(announce);
			}
		}

		private void announce(UUID playerId, boolean away) {
			if (settings.broadcast()) {
				Player player = Bukkit.getPlayer(playerId);
				String name = player != null ? player.getName() : "Someone";
				Bukkit.getServer().sendMessage(api.messages().get(away ? "afk.enter-broadcast" : "afk.exit-broadcast",
						dev.maliks.api.Placeholder.of("player", name)));
			}
			if (!settings.soundEnabled() || sound == null) {
				return;
			}
			Player player = Bukkit.getPlayer(playerId);
			if (player != null) {
				player.playSound(player.getLocation(), sound, (float) settings.volume(), (float) settings.pitch());
			}
		}
	}
}
