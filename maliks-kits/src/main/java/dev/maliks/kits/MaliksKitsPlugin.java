package dev.maliks.kits;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.menu.MenuService;
import dev.maliks.kits.api.KitClaimResult;
import dev.maliks.kits.api.KitService;
import dev.maliks.kits.command.KitAdminCommand;
import dev.maliks.kits.command.KitCommand;
import dev.maliks.kits.command.KitsCommand;
import dev.maliks.kits.config.KitSettings;
import dev.maliks.kits.grant.KitGiver;
import dev.maliks.kits.grant.PaperKitGiver;
import dev.maliks.kits.kit.KitServiceImpl;
import dev.maliks.kits.menu.KitsMenu;
import dev.maliks.kits.storage.KitRepository;
import dev.maliks.kits.util.Durations;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksKits: configurable kits with cooldowns, permission tiers, one-time
 * claims and a preview menu.
 *
 * <p>
 * Repeating kits store their last claim time in the shared MaliksCore database
 * so several servers enforce the same cooldown. One-time kits are recorded in
 * Core's claim ledger.
 */
public final class MaliksKitsPlugin extends JavaPlugin {

	private MaliksAPI api;
	private ClaimService claims;
	private MenuService menuService;
	private KitSettings settings;
	private KitRepository repository;
	private KitGiver giver;
	private KitServiceImpl kitService;
	private KitsMenu menu;
	private final Clock clock = Clock.systemUTC();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksKits cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.claims = api.services().find(ClaimService.class).orElse(null);
		this.menuService = api.services().find(MenuService.class).orElse(null);
		if (claims == null || menuService == null) {
			getLogger().severe(
					"MaliksCore claim/menu services are missing. Update MaliksCore to a build that provides them.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = KitSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("kits", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the kits schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new KitRepository(api.storage());
		this.giver = new PaperKitGiver(this);
		buildService();
		this.menu = new KitsMenu(this);

		registerCommands();
		long oneTime = settings.kits().values().stream().filter(kit -> kit.oneTime()).count();
		getLogger().info(() -> "MaliksKits " + getPluginMeta().getVersion() + " enabled (kits: "
				+ settings.kits().size() + ", one-time: " + oneTime + ", default cooldown: "
				+ settings.defaultCooldownSeconds() + "s, tiers: " + settings.cooldownTiers().size() + ")");
	}

	@Override
	public void onDisable() {
		if (api != null) {
			api.services().unregister(KitService.class);
		}
	}

	/** Reloads configuration, rebuilds the kit service and reloads messages. */
	public void reload() {
		reloadConfig();
		this.settings = KitSettings.load(getConfig());
		buildService();
		api.messages().reload();
	}

	private void buildService() {
		KitServiceImpl service = new KitServiceImpl(settings, claims, repository, (playerId, node) -> {
			if (node == null || node.isBlank()) {
				return true;
			}
			Player player = getServer().getPlayer(playerId);
			return player != null && player.hasPermission(node);
		}, giver, clock);
		this.kitService = service;
		api.services().register(KitService.class, service);
	}

	private void registerCommands() {
		KitCommand kit = new KitCommand(this);
		setExecutor("kit", kit, kit);
		setExecutor("kits", new KitsCommand(this));
		KitAdminCommand admin = new KitAdminCommand(this);
		setExecutor("kitadmin", admin, admin);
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

	/** Announces a claim result to the player. */
	public void announceClaim(Player player, KitClaimResult result) {
		switch (result.status()) {
			case CLAIMED -> messages().send(player, "kits.claimed", Placeholder.of("kit", result.kitId()));
			case ON_COOLDOWN -> messages().send(player, "kits.on-cooldown", Placeholder.of("kit", result.kitId()),
					Placeholder.of("time", Durations.format(result.remainingMillis())));
			case ALREADY_CLAIMED ->
				messages().send(player, "kits.already-claimed", Placeholder.of("kit", result.kitId()));
			case UNKNOWN -> messages().send(player, "kits.unknown", Placeholder.of("kit", result.kitId()));
			case NO_PERMISSION -> messages().send(player, "kits.no-permission", Placeholder.of("kit", result.kitId()));
		}
	}

	/**
	 * Runs {@code action} on the main thread after a database future completes.
	 * Failures are logged and reported to the player.
	 */
	public <T> void complete(CompletableFuture<T> future, Player player, Consumer<T> action) {
		future.whenComplete((value, error) -> scheduler().runSync(() -> {
			if (error != null) {
				Throwable cause = error instanceof CompletionException && error.getCause() != null
						? error.getCause()
						: error;
				getLogger().warning("Kit storage operation failed: " + cause.getMessage());
				if (player != null && player.isOnline()) {
					messages().send(player, "kits.failed");
				}
				return;
			}
			if (player == null || player.isOnline()) {
				action.accept(value);
			}
		}));
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public ClaimService claims() {
		return claims;
	}

	public MenuService menuService() {
		return menuService;
	}

	public KitSettings settings() {
		return settings;
	}

	public KitRepository repository() {
		return repository;
	}

	public KitServiceImpl kitService() {
		return kitService;
	}

	public KitsMenu menu() {
		return menu;
	}
}
