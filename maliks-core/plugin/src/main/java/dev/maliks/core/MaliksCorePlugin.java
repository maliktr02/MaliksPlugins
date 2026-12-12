package dev.maliks.core;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.MaliksAPI;
import dev.maliks.core.command.CoreCommand;
import dev.maliks.core.common.event.SimpleEventBus;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.core.config.CoreSettings;
import dev.maliks.core.message.MessageService;
import dev.maliks.core.scheduler.PaperScheduler;
import dev.maliks.core.service.ServiceRegistryImpl;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksPlugins çekirdeği.
 *
 * <p>
 * Açılış sırası: yapılandırma → veritabanı → servisler → mesajlar → komutlar.
 * Herhangi bir adım başarısız olursa eklenti güvenli biçimde devre dışı
 * bırakılır; yarım kalmış bir ekosistem çalıştırılmaz.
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
		this.messages = new MessageService(settings.locale());
		this.messages.register(this);

		DatabaseSettings databaseSettings = settings.storage().toDatabaseSettings(getDataFolder().toPath());
		try {
			prepareSqliteDirectory(databaseSettings);
			this.dataSource = DatabaseFactory.create(databaseSettings);
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Veritabanı bağlantısı kurulamadı (" + databaseSettings.dialect() + ")",
					exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.storage = new JdbcStorage(dataSource, databaseSettings.dialect(),
				Math.max(2, databaseSettings.poolSize()));
		this.api = new CoreApi(getPluginMeta().getVersion(), services, events, scheduler, messages, storage);

		getServer().getServicesManager().register(MaliksAPI.class, api, this, ServicePriority.Normal);
		CoreCommand coreCommand = new CoreCommand(this);
		if (getCommand("maliks") != null) {
			getCommand("maliks").setExecutor(coreCommand);
			getCommand("maliks").setTabCompleter(coreCommand);
		} else {
			getLogger().warning("'maliks' komutu plugin.yml içinde tanımlı değil; komut kullanılamayacak.");
		}

		getLogger().info(() -> "MaliksCore " + api.version() + " etkinleştirildi (" + databaseSettings.dialect() + ", "
				+ (System.currentTimeMillis() - startedAt) + " ms)");
	}

	@Override
	public void onDisable() {
		getServer().getServicesManager().unregisterAll(this);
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
	 * Yapılandırmayı ve mesajları yeniden yükler. Depolama ayarları için yeniden
	 * başlatma gerekir.
	 */
	public void reloadEcosystem() {
		String previousStorage = settings.storage().typeName();
		reloadConfig();
		this.settings = CoreSettings.load(getConfig());
		this.messages.reload();
		if (!previousStorage.equalsIgnoreCase(settings.storage().typeName())) {
			getLogger().warning("Depolama türü değişti; etkili olması için sunucuyu yeniden başlatın.");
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
			throw new UncheckedIOException("SQLite klasörü oluşturulamadı: " + parent, exception);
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
