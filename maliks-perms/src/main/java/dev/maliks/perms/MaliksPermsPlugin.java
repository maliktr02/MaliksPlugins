package dev.maliks.perms;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.perms.PermissionContext;
import dev.maliks.api.perms.PermsService;
import dev.maliks.perms.bukkit.BukkitPermsInjector;
import dev.maliks.perms.command.PermsCommand;
import dev.maliks.perms.config.PermsSettings;
import dev.maliks.perms.engine.PermsEngine;
import dev.maliks.perms.listener.PlayerListener;
import dev.maliks.perms.placeholder.PermsPlaceholderExpansion;
import dev.maliks.perms.vault.VaultPermissionBridge;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksPerms: standalone permissions, groups, tracks and contexts.
 *
 * <p>
 * Resolution is served from an in-memory snapshot. Writes bump a shared version
 * row so other servers can pick up changes through the sync poll. Bukkit
 * permission checks are routed through {@link PermsEngine} by replacing each
 * player's permissible, with Vault and PlaceholderAPI bridges on top.
 */
public final class MaliksPermsPlugin extends JavaPlugin {

	private MaliksAPI api;
	private PermsSettings settings;
	private PermsEngine engine;
	private final BukkitPermsInjector injector = new BukkitPermsInjector(getLogger());
	private PermsPlaceholderExpansion placeholderExpansion;
	private MaliksScheduler.MaliksTask syncTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksPerms cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = PermsSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("perms", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the permissions schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.engine = new PermsEngine(api.storage(), settings, Clock.systemUTC());
		try {
			engine.reload().join();
			engine.ensureDefaultGroup().join();
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not load permissions data", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		api.services().register(PermsService.class, engine);

		registerCommands();
		getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
		for (Player online : Bukkit.getOnlinePlayers()) {
			injector.inject(online, engine, this::context);
		}
		hookVault();
		hookPlaceholderApi();
		startSyncTask();

		getLogger().info(() -> "MaliksPerms " + getPluginMeta().getVersion() + " enabled (" + engine.groupNames().size()
				+ " groups, " + engine.snapshot().users().size() + " players, default: " + settings.defaultGroup()
				+ ", unmapped: " + settings.unmappedPermissions() + ", server: "
				+ (context().server() == null ? "-" : context().server()) + ")");
	}

	@Override
	public void onDisable() {
		if (syncTask != null) {
			syncTask.cancel();
			syncTask = null;
		}
		injector.restoreAll();
		if (placeholderExpansion != null) {
			placeholderExpansion.unregister();
			placeholderExpansion = null;
		}
		if (api != null) {
			api.services().unregister(PermsService.class);
		}
	}

	/**
	 * Called on join: inject the permissible and make sure the player row exists.
	 */
	public void handleJoin(Player player) {
		injector.inject(player, engine, this::context);
		engine.ensureUser(player.getUniqueId(), player.getName()).exceptionally(failure -> {
			logFailure("Could not prepare permissions data for " + player.getName(), failure);
			return null;
		});
	}

	/** Reloads config, messages and the snapshot. */
	public CompletableFuture<Void> reload() {
		reloadConfig();
		this.settings = PermsSettings.load(getConfig());
		engine.configure(settings);
		api.messages().reload();
		return engine.reload().thenCompose(ignored -> engine.ensureDefaultGroup());
	}

	private void startSyncTask() {
		if (syncTask != null) {
			syncTask.cancel();
			syncTask = null;
		}
		int interval = settings.syncIntervalSeconds();
		if (interval <= 0) {
			return;
		}
		this.syncTask = api.scheduler().runAsyncTimer(() -> engine.syncIfChanged().exceptionally(failure -> {
			logFailure("Permission sync check failed", failure);
			return false;
		}), interval, interval, TimeUnit.SECONDS);
	}

	private void registerCommands() {
		PermsCommand command = new PermsCommand(this);
		PluginCommand pluginCommand = getCommand("perms");
		if (pluginCommand == null) {
			getLogger().warning("Command 'perms' is not declared in plugin.yml.");
			return;
		}
		pluginCommand.setExecutor(command);
		pluginCommand.setTabCompleter(command);
	}

	private void hookVault() {
		if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
			return;
		}
		try {
			Class.forName("net.milkbowl.vault.permission.Permission");
			VaultPermissionBridge bridge = new VaultPermissionBridge(this);
			getServer().getServicesManager().register(net.milkbowl.vault.permission.Permission.class, bridge, this,
					ServicePriority.Highest);
			getLogger().info("Registered as the Vault permission provider.");
		} catch (ClassNotFoundException | LinkageError exception) {
			getLogger().warning("Vault is present but its permission API could not be loaded.");
		}
	}

	private void hookPlaceholderApi() {
		if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
			return;
		}
		try {
			Class.forName("me.clip.placeholderapi.expansion.PlaceholderExpansion");
			this.placeholderExpansion = new PermsPlaceholderExpansion(this);
			if (placeholderExpansion.register()) {
				getLogger().info("Registered the PlaceholderAPI expansion (%maliks_perms_prefix%).");
			} else {
				this.placeholderExpansion = null;
			}
		} catch (ClassNotFoundException | LinkageError exception) {
			getLogger().warning("PlaceholderAPI is present but its API could not be loaded.");
		}
	}

	private void logFailure(String message, Throwable failure) {
		Throwable cause = failure instanceof java.util.concurrent.CompletionException && failure.getCause() != null
				? failure.getCause()
				: failure;
		getLogger().log(Level.WARNING, message, cause);
	}

	/** Context used for Bukkit, Vault and placeholder checks on this server. */
	public PermissionContext context() {
		String server = settings.serverName();
		if (server == null || server.isBlank()) {
			server = Bukkit.getServer().getName();
		}
		return new PermissionContext(null, server);
	}

	public MaliksAPI api() {
		return api;
	}

	public PermsSettings settings() {
		return settings;
	}

	public PermsEngine engine() {
		return engine;
	}

	public BukkitPermsInjector injector() {
		return injector;
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
