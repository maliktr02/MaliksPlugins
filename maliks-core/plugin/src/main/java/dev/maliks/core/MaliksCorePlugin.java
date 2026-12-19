package dev.maliks.core;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.MaliksAPI;
import dev.maliks.api.Migration;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.inventory.VirtualInventoryService;
import dev.maliks.api.menu.MenuService;
import dev.maliks.core.command.CoreCommand;
import dev.maliks.core.common.claim.JdbcClaimService;
import dev.maliks.core.common.event.SimpleEventBus;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.core.config.CoreSettings;
import dev.maliks.core.inventory.PaperVirtualInventoryService;
import dev.maliks.core.menu.PaperMenuService;
import dev.maliks.core.message.MessageService;
import dev.maliks.core.scheduler.PaperScheduler;
import dev.maliks.core.service.ServiceRegistryImpl;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The MaliksPlugins core.
 *
 * <p>
 * Startup order: configuration → database → services → messages → commands. If
 * any step fails the plugin disables itself cleanly; a half-initialised
 * ecosystem is never exposed.
 */
public final class MaliksCorePlugin extends JavaPlugin {

	private CoreSettings settings;
	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private SimpleEventBus events;
	private ExecutorService eventExecutor;
	private PaperScheduler scheduler;
	private ServiceRegistryImpl services;
	private MessageService messages;
	private PaperMenuService menuService;
	private PaperVirtualInventoryService virtualInventories;
	private ClaimService claimService;
	private CoreApi api;

	@Override
	public void onEnable() {
		long startedAt = System.currentTimeMillis();
		saveDefaultConfig();
		this.settings = CoreSettings.load(getConfig());
		this.services = new ServiceRegistryImpl();
		this.eventExecutor = Executors.newCachedThreadPool(new NamedThreadFactory("Maliks-Events"));
		this.events = new SimpleEventBus(eventExecutor, getLogger());
		this.scheduler = new PaperScheduler(this);
		this.messages = new MessageService(settings.locale(), settings.playerLocale());
		this.messages.register(this);

		DatabaseSettings databaseSettings = settings.storage().toDatabaseSettings(getDataFolder().toPath());
		try {
			prepareSqliteDirectory(databaseSettings);
			this.dataSource = DatabaseFactory.create(databaseSettings);
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not connect to the database (" + databaseSettings.dialect() + ")",
					exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.storage = new JdbcStorage(dataSource, databaseSettings.dialect(),
				Math.max(2, databaseSettings.poolSize()));
		try {
			storage.applyMigrations("core", getClassLoader(),
					List.of(new Migration(1, "db/" + storage.dialect() + "/V1__claims.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the core claim schema", exception);
			if (storage != null) {
				storage.close();
			}
			if (dataSource != null) {
				dataSource.close();
			}
			if (eventExecutor != null) {
				eventExecutor.shutdown();
			}
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.claimService = new JdbcClaimService(storage);
		this.menuService = new PaperMenuService(this, scheduler);
		this.virtualInventories = new PaperVirtualInventoryService(scheduler);
		services.register(ClaimService.class, claimService);
		services.register(MenuService.class, menuService);
		services.register(VirtualInventoryService.class, virtualInventories);
		getServer().getPluginManager().registerEvents(menuService, this);
		getServer().getPluginManager().registerEvents(virtualInventories, this);

		this.api = new CoreApi(getPluginMeta().getVersion(), services, events, scheduler, messages, storage);

		getServer().getServicesManager().register(MaliksAPI.class, api, this, ServicePriority.Normal);
		CoreCommand coreCommand = new CoreCommand(this);
		if (getCommand("maliks") != null) {
			getCommand("maliks").setExecutor(coreCommand);
			getCommand("maliks").setTabCompleter(coreCommand);
		} else {
			getLogger().warning("Command 'maliks' is not declared in plugin.yml; the command will be unavailable.");
		}

		getLogger().info(() -> "MaliksCore " + api.version() + " enabled (" + databaseSettings.dialect() + ", "
				+ (System.currentTimeMillis() - startedAt) + " ms)");
	}

	@Override
	public void onDisable() {
		getServer().getServicesManager().unregisterAll(this);
		if (virtualInventories != null) {
			virtualInventories.shutdown();
		}
		if (services != null) {
			services.unregister(ClaimService.class);
			services.unregister(MenuService.class);
			services.unregister(VirtualInventoryService.class);
		}
		if (storage != null) {
			storage.close();
		}
		if (dataSource != null) {
			dataSource.close();
		}
		if (eventExecutor != null) {
			eventExecutor.shutdown();
		}
	}

	/**
	 * Reloads configuration and messages. Storage settings require a restart.
	 */
	public void reloadEcosystem() {
		String previousStorage = settings.storage().typeName();
		reloadConfig();
		this.settings = CoreSettings.load(getConfig());
		if (messages.configure(settings.locale(), settings.playerLocale())) {
			getLogger().info(() -> "The default message locale is now " + messages.defaultLocale() + ".");
		}
		this.messages.reload();
		if (!previousStorage.equalsIgnoreCase(settings.storage().typeName())) {
			getLogger().warning("The storage type changed; restart the server for it to take effect.");
		}
	}

	public MaliksAPI api() {
		return api;
	}

	public MessageService messages() {
		return messages;
	}

	public JdbcStorage storage() {
		return storage;
	}

	public PaperScheduler scheduler() {
		return scheduler;
	}

	public ClaimService claims() {
		return claimService;
	}

	public PaperMenuService menus() {
		return menuService;
	}

	private void prepareSqliteDirectory(DatabaseSettings databaseSettings) {
		if (databaseSettings.type() != DatabaseSettings.Type.SQLITE) {
			return;
		}
		Path file = databaseSettings.file();
		Path parent = file.getParent();
		if (parent == null) {
			return;
		}
		try {
			Files.createDirectories(parent);
		} catch (IOException exception) {
			throw new UncheckedIOException("Could not create the SQLite directory: " + parent, exception);
		}
	}

	private static final class NamedThreadFactory implements java.util.concurrent.ThreadFactory {

		private final String prefix;
		private final AtomicInteger counter = new AtomicInteger();

		private NamedThreadFactory(String prefix) {
			this.prefix = prefix;
		}

		@Override
		public Thread newThread(Runnable runnable) {
			Thread thread = new Thread(runnable, prefix + "-" + counter.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		}
	}
}
