package dev.maliks.jobs;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksEvents.Subscription;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.menu.MenuService;
import dev.maliks.api.stats.CounterIncrementedEvent;
import dev.maliks.api.stats.StatsService;
import dev.maliks.jobs.command.JobsCommand;
import dev.maliks.jobs.config.JobsSettings;
import dev.maliks.jobs.config.JobsSettings.Job;
import dev.maliks.jobs.economy.EconomyBridge;
import dev.maliks.jobs.economy.VaultEconomyBridge;
import dev.maliks.jobs.engine.JobsEngine;
import dev.maliks.jobs.listener.JobsListener;
import dev.maliks.jobs.menu.JobsMenus;
import dev.maliks.jobs.storage.JobsRepository;
import dev.maliks.jobs.storage.JobsRepository.Row;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksJobs: XP jobs fed by the MaliksStats activity feed.
 *
 * <p>
 * The module listens to nothing itself: every block break, kill or fish is a
 * {@link CounterIncrementedEvent} on the Core event bus, published by
 * MaliksStats (the suite's single activity listener). Selected jobs earn XP and
 * Vault money from those events; progress lives in memory, flushes to the
 * database on a timer, and level rewards are paid idempotently through the Core
 * claim ledger, so neither a crash nor a duplicated event ever pays twice.
 * Per-level bonus permissions are attached with plain Bukkit attachments, which
 * the MaliksPerms permissible honours for undefined nodes.
 */
public final class MaliksJobsPlugin extends JavaPlugin {

	private MaliksAPI api;
	private volatile JobsSettings settings;
	private JobsRepository repository;
	private JobsEngine engine;
	private EconomyBridge economy;
	private StatsService stats;
	private ClaimService claims;
	private JobsMenus menus;
	private Subscription activityFeed;
	private MaliksTask flushTask;
	private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksJobs cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		api.messages().register(this);
		saveDefaultConfig();
		this.settings = JobsSettings.load(getConfig());
		api.storage().applyMigrations("jobs", getClassLoader(),
				List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

		this.repository = new JobsRepository(api.storage());
		this.economy = new VaultEconomyBridge();
		this.stats = StatsService.findOrNoop(api.services());
		this.claims = api.services().find(ClaimService.class).orElse(null);
		if (claims == null) {
			getLogger().warning("No ClaimService found; level-up rewards may pay twice across restarts.");
		}
		this.menus = new JobsMenus(this);
		this.engine = new JobsEngine(settings, new Bridge());

		this.activityFeed = api.events().subscribe(CounterIncrementedEvent.class,
				event -> engine.onIncrement(event.player(), event.counter(), event.delta()));
		getServer().getPluginManager().registerEvents(new JobsListener(this), this);
		registerCommands();
		for (Player online : Bukkit.getOnlinePlayers()) {
			handleJoin(online);
		}
		startFlushTask();

		getLogger().info(() -> "MaliksJobs " + getPluginMeta().getVersion() + " enabled with " + settings.jobs().size()
				+ " jobs");
	}

	@Override
	public void onDisable() {
		if (flushTask != null) {
			flushTask.cancel();
		}
		if (activityFeed != null) {
			activityFeed.close();
		}
		if (engine != null) {
			engine.flush();
		}
		attachments.clear();
	}

	/** Reloads configuration and messages; progress and timers keep running. */
	public void reload() {
		reloadConfig();
		this.settings = JobsSettings.load(getConfig());
		api.messages().reload();
		if (flushTask != null) {
			flushTask.cancel();
		}
		startFlushTask();
		for (Player player : Bukkit.getOnlinePlayers()) {
			refreshAttachments(player);
		}
	}

	private void startFlushTask() {
		long seconds = settings.flushSeconds();
		this.flushTask = api.scheduler().runAsyncTimer(() -> engine.flush(), seconds, seconds, TimeUnit.SECONDS);
	}

	private void registerCommands() {
		PluginCommand jobs = getCommand("jobs");
		if (jobs != null) {
			jobs.setExecutor(new JobsCommand(this));
			jobs.setTabCompleter(new JobsCommand(this));
		} else {
			getLogger().warning("Command 'jobs' is not declared in plugin.yml.");
		}
	}

	// ------------------------------------------------------------- life cycle

	/** Loads stored progress into memory; call from the main thread on join. */
	public void handleJoin(Player player) {
		UUID id = player.getUniqueId();
		repository.loadAll(id).thenCombine(repository.findSelection(id), (rows, selection) -> {
			engine.loadPlayer(id, rows, selection);
			return selection;
		}).thenAccept(ignored -> api.scheduler().runSync(() -> {
			if (player.isOnline()) {
				refreshAttachments(player);
			}
		})).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not load job data for " + player.getName(), failure);
			return null;
		});
	}

	/** Persists and forgets one player; call on quit. */
	public void handleQuit(Player player) {
		UUID id = player.getUniqueId();
		attachments.remove(id);
		engine.flush(id);
		engine.forget(id);
	}

	// ------------------------------------------------------------- game flows

	/** Selects an unlocked job for the player. */
	public void selectJob(Player player, Job job) {
		if (!job.permission().isBlank() && !player.hasPermission(job.permission())) {
			messages().send(player, "jobs.locked", Placeholder.of("job", job.display()));
			return;
		}
		engine.select(player.getUniqueId(), job.id());
		repository.setSelection(player.getUniqueId(), job.id()).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not store job selection", failure);
			return null;
		});
		refreshAttachments(player);
		messages().send(player, "jobs.selected", Placeholder.of("job", job.display()));
	}

	/** Clears the player's job. */
	public void leaveJob(Player player) {
		engine.leave(player.getUniqueId());
		repository.deleteSelection(player.getUniqueId()).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not clear job selection", failure);
			return null;
		});
		refreshAttachments(player);
		messages().send(player, "jobs.left");
	}

	/** Writes XP straight into progress (admin cheat); works offline too. */
	public void cheatXp(UUID target, String targetName, Job job, long xp, CommandSender sender) {
		engine.setCheat(target, job.id(), xp);
		messages().send(sender, "jobs.cheat-done", Placeholder.of("player", targetName), Placeholder.of("xp", xp),
				Placeholder.of("job", job.display()));
		Player online = Bukkit.getPlayer(target);
		if (online != null) {
			refreshAttachments(online);
		}
	}

	// ----------------------------------------------------------------- menus

	public void openBrowse(Player player) {
		api.services().require(MenuService.class).open(player, menus.browse(player));
	}

	public void openInfo(Player player, Job job) {
		api.services().require(MenuService.class).open(player, menus.info(job, player));
	}

	// --------------------------------------------------------- attachments

	/** Rebuilds the per-level bonus permission attachment of one player. */
	public void refreshAttachments(Player player) {
		PermissionAttachment old = attachments.remove(player.getUniqueId());
		if (old != null) {
			player.removeAttachment(old);
		}
		List<String> nodes = engine.bonusPermissions(player.getUniqueId());
		if (nodes.isEmpty()) {
			return;
		}
		PermissionAttachment attachment = player.addAttachment(this);
		for (String node : nodes) {
			attachment.setPermission(node, true);
		}
		attachments.put(player.getUniqueId(), attachment);
	}

	// ------------------------------------------------------------------ misc

	/** Completes a storage future with main-thread delivery and one log line. */
	public <T> void complete(CompletableFuture<T> future, Consumer<T> onSuccess) {
		future.thenAccept(value -> api.scheduler().runSync(() -> onSuccess.accept(value))).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Jobs storage failed", failure);
			return null;
		});
	}

	public Optional<Job> job(String id) {
		return settings.job(id);
	}

	public JobsEngine engine() {
		return engine;
	}

	public JobsSettings settings() {
		return settings;
	}

	public StatsService stats() {
		return stats;
	}

	public EconomyBridge economy() {
		return economy;
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	/** Best known name for a player id; falls back to "Unknown". */
	public String displayName(UUID player) {
		Player online = Bukkit.getPlayer(player);
		if (online != null) {
			return online.getName();
		}
		String cached = Bukkit.getOfflinePlayer(player).getName();
		return cached != null ? cached : "Unknown";
	}

	/** Wires the engine to storage, money, claims and the Stats leaderboard. */
	private final class Bridge implements JobsEngine.Gateways {

		@Override
		public void persist(List<Row> rows) {
			repository.saveAll(rows).exceptionally(failure -> {
				getLogger().log(Level.WARNING, "Could not persist job progress", failure);
				return null;
			});
		}

		@Override
		public void pay(UUID player, BigDecimal amount) {
			if (!economy.deposit(player, amount)) {
				getLogger().warning(() -> "Could not pay " + amount.toPlainString() + " job earnings to " + player);
			}
		}

		@Override
		public void levelReward(UUID player, Job job, int level, BigDecimal amount) {
			String rewardKey = "jobs:" + job.id() + ":level:" + level;
			if (claims == null) {
				pay(player, amount);
				notifyLevel(player, job, level);
				return;
			}
			claims.claim(player, rewardKey, "always").thenAccept(result -> {
				if (result.claimed()) {
					pay(player, amount);
					notifyLevel(player, job, level);
				}
			}).exceptionally(failure -> {
				getLogger().log(Level.WARNING, "Could not claim job level reward " + rewardKey, failure);
				return null;
			});
		}

		@Override
		public void mirrorXp(UUID player, String job, long xp) {
			stats.increment(player, settings.mirrorPrefix() + job, xp);
		}

		@Override
		public void notifyLevel(UUID player, Job job, int level) {
			api.scheduler().runSync(() -> {
				Player online = Bukkit.getPlayer(player);
				if (online != null) {
					messages().send(online, "jobs.level-up", Placeholder.of("job", job.display()),
							Placeholder.of("level", level));
					refreshAttachments(online);
				}
			});
		}
	}
}
