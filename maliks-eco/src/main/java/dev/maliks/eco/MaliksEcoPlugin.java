package dev.maliks.eco;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksEvents;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.economy.BalanceChangeEvent;
import dev.maliks.eco.api.EconomyService;
import dev.maliks.eco.command.BalanceCommand;
import dev.maliks.eco.command.BaltopCommand;
import dev.maliks.eco.command.EcoAdminCommand;
import dev.maliks.eco.command.PayCommand;
import dev.maliks.eco.config.EcoSettings;
import dev.maliks.eco.economy.JdbcEconomyService;
import dev.maliks.eco.listener.PlayerJoinListener;
import dev.maliks.eco.placeholder.EcoPlaceholderExpansion;
import dev.maliks.eco.util.EcoFormat;
import dev.maliks.eco.vault.VaultEconomyBridge;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksEco: player economy.
 *
 * <p>
 * Uses the MaliksCore services: storage, messages, events and the scheduler.
 * The plugin refuses to start without Core, because a half-working economy can
 * lead to data loss.
 */
public final class MaliksEcoPlugin extends JavaPlugin {

	private MaliksAPI api;
	private EconomyService economy;
	private EcoSettings settings;
	private EcoFormat economyFormat;
	private final Map<UUID, BigDecimal> balanceCache = new ConcurrentHashMap<>();
	private MaliksEvents.Subscription balanceSubscription;
	private EcoPlaceholderExpansion placeholderExpansion;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksEco cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = EcoSettings.load(getConfig());
		this.economyFormat = new EcoFormat(settings);
		api.messages().register(this);

		try {
			api.storage().applyMigrations("eco", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the economy schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		JdbcEconomyService service = new JdbcEconomyService(api.storage(), settings, api.events(), getLogger());
		this.economy = service;
		api.services().register(EconomyService.class, economy);

		this.balanceSubscription = api.events().subscribe(BalanceChangeEvent.class, event -> {
			if (event.currency().equals(settings.currency())) {
				balanceCache.put(event.uuid(), event.newBalance());
			}
		});

		registerCommands();
		getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
		hookVault();
		hookPlaceholderApi();

		getLogger().info(() -> "MaliksEco " + getPluginMeta().getVersion() + " enabled (" + settings.displayNamePlural()
				+ ", starting balance: " + economyFormat.amount(settings.startingBalance()) + ")");
	}

	@Override
	public void onDisable() {
		if (placeholderExpansion != null) {
			placeholderExpansion.unregister();
			placeholderExpansion = null;
		}
		if (api != null && economy != null) {
			api.services().unregister(EconomyService.class);
		}
		if (balanceSubscription != null) {
			balanceSubscription.close();
			balanceSubscription = null;
		}
		balanceCache.clear();
	}

	private void registerCommands() {
		setExecutor("balance", new BalanceCommand(this));
		setExecutor("pay", new PayCommand(this));
		setExecutor("baltop", new BaltopCommand(this));
		EcoAdminCommand admin = new EcoAdminCommand(this);
		setExecutor("eco", admin);
		PluginCommand ecoCommand = getCommand("eco");
		if (ecoCommand != null) {
			ecoCommand.setTabCompleter(admin);
		}
	}

	private void setExecutor(String name, org.bukkit.command.CommandExecutor executor) {
		PluginCommand command = getCommand(name);
		if (command == null) {
			getLogger().warning("Command '" + name + "' is not declared in plugin.yml.");
			return;
		}
		command.setExecutor(executor);
	}

	private void hookVault() {
		if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
			return;
		}
		try {
			Class.forName("net.milkbowl.vault.economy.Economy");
			VaultEconomyBridge bridge = new VaultEconomyBridge(this);
			getServer().getServicesManager().register(net.milkbowl.vault.economy.Economy.class, bridge, this,
					ServicePriority.Highest);
			getLogger().info("Registered as the Vault economy provider.");
		} catch (ClassNotFoundException exception) {
			getLogger().warning("Vault is present but its economy API could not be loaded.");
		}
	}

	private void hookPlaceholderApi() {
		if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
			return;
		}
		this.placeholderExpansion = new EcoPlaceholderExpansion(this);
		if (placeholderExpansion.register()) {
			getLogger().info("Registered the PlaceholderAPI expansion (%maliks_balance%).");
		} else {
			this.placeholderExpansion = null;
		}
	}

	/**
	 * Cached balance, or zero when absent. Intended for often-queried places such
	 * as PlaceholderAPI.
	 */
	public BigDecimal cachedBalance(UUID uuid) {
		return balanceCache.getOrDefault(uuid, BigDecimal.ZERO);
	}

	/** Updates the cached balance for the default currency. */
	public void cacheBalance(UUID uuid, BigDecimal balance) {
		if (balance == null) {
			balanceCache.remove(uuid);
			return;
		}
		balanceCache.put(uuid, balance);
	}

	public EconomyService economy() {
		return economy;
	}

	public EcoSettings settings() {
		return settings;
	}

	public EcoFormat economyFormat() {
		return economyFormat;
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
