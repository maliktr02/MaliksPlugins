package dev.maliks.audit;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksEvents;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditService;
import dev.maliks.api.audit.AuditType;
import dev.maliks.api.economy.BalanceChangeEvent;
import dev.maliks.api.moderation.PunishmentAppliedEvent;
import dev.maliks.api.moderation.PunishmentRevokedEvent;
import dev.maliks.audit.command.AuditAdminCommand;
import dev.maliks.audit.command.AuditCommand;
import dev.maliks.audit.config.AuditSettings;
import dev.maliks.audit.listener.AuditListener;
import dev.maliks.audit.log.AuditRecorder;
import dev.maliks.audit.storage.AuditRepository;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksAudit: block, command, chat and session history with {@code /audit}
 * queries and a retention purge.
 *
 * <p>
 * Events are buffered by {@link AuditRecorder} and written in batches, so
 * recording never queries the database from the game loop. The module also
 * implements the Core {@link AuditService} contract, which lets other modules
 * log through it without a dependency on this jar.
 */
public final class MaliksAuditPlugin extends JavaPlugin {

	private MaliksAPI api;
	private AuditSettings settings;
	private AuditRepository repository;
	private AuditRecorder recorder;
	private MaliksEventsHolder subscriptions;
	private MaliksTask flushTask;
	private MaliksTask purgeTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksAudit cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = AuditSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("audit", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the audit schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new AuditRepository(api.storage());
		this.recorder = new AuditRecorder(repository, settings, getLogger());
		api.services().register(AuditService.class, recorder);

		getServer().getPluginManager().registerEvents(new AuditListener(recorder, this::settings), this);
		this.subscriptions = new MaliksEventsHolder(api);

		registerCommands();
		startTasks();
		getLogger().info(() -> "MaliksAudit " + getPluginMeta().getVersion() + " enabled (types: "
				+ settings.logged().size() + ", retention: " + settings.retentionDays() + "d, queue: "
				+ settings.queueCapacity() + ", batch: " + settings.batchSize() + ")");
	}

	@Override
	public void onDisable() {
		if (flushTask != null) {
			flushTask.cancel();
		}
		if (purgeTask != null) {
			purgeTask.cancel();
		}
		if (subscriptions != null) {
			subscriptions.close();
		}
		if (recorder != null) {
			recorder.flushBlocking();
		}
		if (api != null) {
			api.services().unregister(AuditService.class);
		}
	}

	/** Reloads configuration and messages; queue and toggles apply immediately. */
	public void reload() {
		reloadConfig();
		this.settings = AuditSettings.load(getConfig());
		recorder.updateSettings(settings);
		api.messages().reload();
	}

	private void startTasks() {
		flushTask = api.scheduler().runAsyncTimer(this::flushQuietly, settings.flushIntervalSeconds(),
				settings.flushIntervalSeconds(), TimeUnit.SECONDS);
		purgeTask = api.scheduler().runAsyncTimer(this::purgeQuietly, settings.purgeIntervalMinutes(),
				settings.purgeIntervalMinutes(), TimeUnit.MINUTES);
	}

	private void flushQuietly() {
		try {
			recorder.flush().join();
		} catch (Exception exception) {
			getLogger().log(Level.WARNING, "Audit flush failed", exception);
		}
	}

	private void purgeQuietly() {
		int days = settings.retentionDays();
		if (days <= 0) {
			return;
		}
		long cutoff = System.currentTimeMillis() - days * 86_400_000L;
		try {
			int events = repository.purgeEvents(cutoff).join();
			int blocks = repository.purgeBlocks(cutoff).join();
			if (events + blocks > 0) {
				getLogger().info("Audit purge removed " + events + " events and " + blocks + " block records.");
			}
		} catch (Exception exception) {
			getLogger().log(Level.WARNING, "Audit purge failed", exception);
		}
	}

	private void registerCommands() {
		AuditCommand audit = new AuditCommand(this);
		setExecutor("audit", audit, audit);
		AuditAdminCommand admin = new AuditAdminCommand(this);
		setExecutor("auditadmin", admin, admin);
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

	/**
	 * Runs {@code action} on the main thread after a database future completes.
	 * Failures are logged and reported to the sender.
	 */
	public <T> void complete(CompletableFuture<T> future, CommandSender sender, String failureKey, Consumer<T> action) {
		future.whenComplete((value, error) -> api.scheduler().runSync(() -> {
			if (error != null) {
				Throwable cause = error instanceof CompletionException && error.getCause() != null
						? error.getCause()
						: error;
				getLogger().warning("Audit storage operation failed: " + cause.getMessage());
				messages().send(sender, failureKey);
				return;
			}
			if (sender instanceof Player player && !player.isOnline()) {
				return;
			}
			action.accept(value);
		}));
	}

	/** Subscriptions to the Core event bus, closed on disable. */
	private final class MaliksEventsHolder implements AutoCloseable {

		private final MaliksEvents.Subscription punishments;
		private final MaliksEvents.Subscription revokes;
		private final MaliksEvents.Subscription balances;

		private MaliksEventsHolder(MaliksAPI api) {
			this.punishments = api.events().subscribe(PunishmentAppliedEvent.class, this::onPunishment);
			this.revokes = api.events().subscribe(PunishmentRevokedEvent.class, this::onRevoke);
			this.balances = api.events().subscribe(BalanceChangeEvent.class, this::onBalance);
		}

		private void onPunishment(PunishmentAppliedEvent event) {
			if (!settings.logs(AuditType.PUNISHMENT)) {
				return;
			}
			recorder.record(
					AuditEvent
							.player(System.currentTimeMillis(), AuditType.PUNISHMENT, "apply", event.actor(),
									event.actorName(), event.type() + " reason=" + event.reason())
							.targeting(event.targetName()));
		}

		private void onRevoke(PunishmentRevokedEvent event) {
			if (!settings.logs(AuditType.PUNISHMENT)) {
				return;
			}
			recorder.record(AuditEvent
					.player(System.currentTimeMillis(), AuditType.PUNISHMENT, "revoke", event.actor(),
							event.actorName(), event.type() + " reason=" + event.reason())
					.targeting(event.target().toString()));
		}

		private void onBalance(BalanceChangeEvent event) {
			if (!settings.logs(AuditType.ECONOMY)) {
				return;
			}
			recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.ECONOMY, "balance", event.uuid(),
					null, event.currency() + " " + event.oldBalance() + " -> " + event.newBalance() + " ("
							+ event.reason() + ")"));
		}

		@Override
		public void close() {
			punishments.close();
			revokes.close();
			balances.close();
		}
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public AuditSettings settings() {
		return settings;
	}

	public AuditRepository repository() {
		return repository;
	}

	public AuditRecorder recorder() {
		return recorder;
	}
}
