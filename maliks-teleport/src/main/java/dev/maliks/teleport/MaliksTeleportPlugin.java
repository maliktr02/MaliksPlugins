package dev.maliks.teleport;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.MenuService;
import dev.maliks.teleport.api.TeleportService;
import dev.maliks.teleport.command.DelHomeCommand;
import dev.maliks.teleport.command.DelWarpCommand;
import dev.maliks.teleport.command.HomeCommand;
import dev.maliks.teleport.command.HomesCommand;
import dev.maliks.teleport.command.RtpCommand;
import dev.maliks.teleport.command.SetHomeCommand;
import dev.maliks.teleport.command.SetSpawnCommand;
import dev.maliks.teleport.command.SetWarpCommand;
import dev.maliks.teleport.command.SpawnCommand;
import dev.maliks.teleport.command.TpAcceptCommand;
import dev.maliks.teleport.command.TpAdminCommand;
import dev.maliks.teleport.command.TpDenyCommand;
import dev.maliks.teleport.command.TpaCommand;
import dev.maliks.teleport.command.WarpCommand;
import dev.maliks.teleport.command.WarpsCommand;
import dev.maliks.teleport.config.TeleportSettings;
import dev.maliks.teleport.listener.TeleportListener;
import dev.maliks.teleport.menu.HomesMenu;
import dev.maliks.teleport.menu.WarpsMenu;
import dev.maliks.teleport.storage.TeleportRepository;
import dev.maliks.teleport.teleport.CooldownManager;
import dev.maliks.teleport.teleport.RequestManager;
import dev.maliks.teleport.teleport.TeleportServiceImpl;
import dev.maliks.teleport.teleport.WarmupManager;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksTeleport: homes, warps, teleport requests, spawn and safe random
 * teleports.
 *
 * <p>
 * All locations are stored in the shared MaliksCore database so several servers
 * can share homes, warps and spawns. Teleport requests are kept in memory.
 */
public final class MaliksTeleportPlugin extends JavaPlugin {

	private MaliksAPI api;
	private TeleportSettings settings;
	private TeleportRepository repository;
	private MenuService menuService;
	private CooldownManager cooldown;
	private WarmupManager warmup;
	private RequestManager requests;
	private MaliksScheduler.MaliksTask housekeeping;
	private HomesMenu homesMenu;
	private WarpsMenu warpsMenu;
	private TeleportServiceImpl service;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksTeleport cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.menuService = api.services().find(MenuService.class).orElse(null);
		if (menuService == null) {
			getLogger().severe("MaliksCore menu service is missing. Update MaliksCore to a build that provides it.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = TeleportSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("teleport", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the teleport schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new TeleportRepository(api.storage());
		this.cooldown = new CooldownManager();
		this.warmup = new WarmupManager(api.scheduler());
		this.requests = new RequestManager();
		this.homesMenu = new HomesMenu(this);
		this.warpsMenu = new WarpsMenu(this);
		this.service = new TeleportServiceImpl(this);
		api.services().register(TeleportService.class, service);

		registerCommands();
		getServer().getPluginManager().registerEvents(new TeleportListener(this), this);
		this.housekeeping = api.scheduler().runSyncTimer(() -> {
			requests.purgeExpired();
			cooldown.prune();
		}, 20L * 300, 20L * 300);

		getLogger().info(() -> "MaliksTeleport " + getPluginMeta().getVersion() + " enabled (homes: limit "
				+ settings.homes().defaultLimit() + ", warmup: " + settings.teleport().warmupSeconds() + "s, cooldown: "
				+ settings.teleport().cooldownSeconds() + "s)");
	}

	@Override
	public void onDisable() {
		if (housekeeping != null) {
			housekeeping.cancel();
			housekeeping = null;
		}
		if (warmup != null) {
			warmup.cancelAll();
		}
		if (cooldown != null) {
			cooldown.clearAll();
		}
		if (api != null) {
			api.services().unregister(TeleportService.class);
		}
	}

	/** Reloads configuration and all message files. */
	public void reload() {
		reloadConfig();
		this.settings = TeleportSettings.load(getConfig());
		api.messages().reload();
	}

	/**
	 * Starts a teleport with warmup and cooldown handling. The success message is
	 * sent after the teleport completes.
	 */
	public void teleport(Player player, Location destination, String successKey, Placeholder... placeholders) {
		UUID playerId = player.getUniqueId();
		if (warmup.isPending(playerId)) {
			messages().send(player, "teleport.warmup-busy");
			return;
		}
		boolean bypass = player.hasPermission("maliks.teleport.bypass");
		if (!bypass) {
			long remaining = cooldown.remainingSeconds(playerId);
			if (remaining > 0L) {
				messages().send(player, "teleport.cooldown", Placeholder.of("seconds", remaining));
				return;
			}
		}
		int warmupSeconds = bypass ? 0 : settings.teleport().warmupSeconds();
		if (warmupSeconds > 0) {
			boolean started = warmup.start(playerId, player.getLocation(), warmupSeconds,
					() -> finishTeleport(player, destination, successKey, placeholders));
			if (!started) {
				messages().send(player, "teleport.warmup-busy");
				return;
			}
			messages().send(player, "teleport.warmup-started", Placeholder.of("seconds", warmupSeconds));
		} else {
			finishTeleport(player, destination, successKey, placeholders);
		}
	}

	private void finishTeleport(Player player, Location destination, String successKey, Placeholder[] placeholders) {
		if (!player.isOnline()) {
			return;
		}
		player.teleportAsync(destination).whenComplete((success, failure) -> api.scheduler().runSync(() -> {
			if (!player.isOnline()) {
				return;
			}
			if (failure != null || !Boolean.TRUE.equals(success)) {
				getLogger().warning("Teleport failed for " + player.getName()
						+ (failure == null ? "" : ": " + failure.getMessage()));
				messages().send(player, "teleport.failed");
				return;
			}
			if (!player.hasPermission("maliks.teleport.bypass")) {
				cooldown.start(player.getUniqueId(), settings.teleport().cooldownSeconds());
			}
			messages().send(player, successKey, placeholders);
		}));
	}

	/**
	 * Builds a location from stored coordinates, or informs the viewer when the
	 * world is not loaded.
	 */
	public Location location(Player viewer, String worldName, double x, double y, double z, float yaw, float pitch) {
		World world = Bukkit.getWorld(worldName);
		if (world == null) {
			messages().send(viewer, "teleport.world-missing", Placeholder.of("world", worldName));
			return null;
		}
		return new Location(world, x, y, z, yaw, pitch);
	}

	/**
	 * Runs {@code action} on the main thread after a database future completes.
	 * Failures are logged and reported to the player.
	 */
	public <T> void complete(java.util.concurrent.CompletableFuture<T> future, Player player,
			java.util.function.Consumer<T> action) {
		future.whenComplete((value, error) -> api.scheduler().runSync(() -> {
			if (error != null) {
				Throwable cause = error instanceof java.util.concurrent.CompletionException && error.getCause() != null
						? error.getCause()
						: error;
				getLogger().warning("Teleport storage operation failed: " + cause.getMessage());
				if (player != null && player.isOnline()) {
					messages().send(player, "teleport.failed");
				}
				return;
			}
			if (player == null || player.isOnline()) {
				action.accept(value);
			}
		}));
	}

	/** Effective home limit for a player, including numeric permission tiers. */
	public int homeLimit(Player player) {
		if (player.hasPermission("maliks.teleport.homes.unlimited")) {
			return Integer.MAX_VALUE;
		}
		int limit = settings.homes().defaultLimit();
		for (int candidate = settings.homes().permissionCeiling(); candidate > limit; candidate--) {
			if (player.hasPermission("maliks.teleport.homes." + candidate)) {
				return candidate;
			}
		}
		return limit;
	}

	private void registerCommands() {
		setExecutor("sethome", new SetHomeCommand(this));
		setExecutor("home", new HomeCommand(this));
		setExecutor("delhome", new DelHomeCommand(this));
		setExecutor("homes", new HomesCommand(this));
		setExecutor("warp", new WarpCommand(this));
		setExecutor("setwarp", new SetWarpCommand(this));
		setExecutor("delwarp", new DelWarpCommand(this));
		setExecutor("warps", new WarpsCommand(this));
		TpaCommand tpa = new TpaCommand(this, RequestManager.Type.TO_TARGET);
		setExecutor("tpa", tpa, tpa);
		TpaCommand tpaHere = new TpaCommand(this, RequestManager.Type.HERE);
		setExecutor("tpahere", tpaHere, tpaHere);
		TpAcceptCommand tpAccept = new TpAcceptCommand(this);
		setExecutor("tpaccept", tpAccept, tpAccept);
		TpDenyCommand tpDeny = new TpDenyCommand(this);
		setExecutor("tpdeny", tpDeny, tpDeny);
		setExecutor("spawn", new SpawnCommand(this));
		setExecutor("setspawn", new SetSpawnCommand(this));
		setExecutor("rtp", new RtpCommand(this));
		setExecutor("tpadmin", new TpAdminCommand(this));
	}

	private void setExecutor(String name, CommandExecutor executor) {
		setExecutor(name, executor, null);
	}

	private void setExecutor(String name, CommandExecutor executor, TabCompleter completer) {
		PluginCommand command = getCommand(name);
		if (command == null) {
			getLogger().warning("Command '" + name + "' is not declared in plugin.yml.");
			return;
		}
		command.setExecutor(executor);
		if (completer != null) {
			command.setTabCompleter(completer);
		}
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public TeleportSettings settings() {
		return settings;
	}

	public TeleportRepository repository() {
		return repository;
	}

	public MenuService menuService() {
		return menuService;
	}

	public CooldownManager cooldown() {
		return cooldown;
	}

	public WarmupManager warmup() {
		return warmup;
	}

	public RequestManager requests() {
		return requests;
	}

	public HomesMenu homesMenu() {
		return homesMenu;
	}

	public WarpsMenu warpsMenu() {
		return warpsMenu;
	}

	public TeleportService service() {
		return service;
	}
}
