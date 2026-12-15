package dev.maliks.rewards;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.menu.MenuService;
import dev.maliks.api.objective.ObjectiveTracker;
import dev.maliks.rewards.api.DailyClaimResult;
import dev.maliks.rewards.api.DailyClaimStatus;
import dev.maliks.rewards.api.DailyStatus;
import dev.maliks.rewards.api.QuestClaimResult;
import dev.maliks.rewards.api.QuestClaimStatus;
import dev.maliks.rewards.api.RewardsService;
import dev.maliks.rewards.api.RewardsServiceImpl;
import dev.maliks.rewards.code.CodeService;
import dev.maliks.rewards.command.RedeemCommand;
import dev.maliks.rewards.command.RewardsCommand;
import dev.maliks.rewards.condition.PlayerConditionContext;
import dev.maliks.rewards.conditional.ConditionalClaimResult;
import dev.maliks.rewards.conditional.ConditionalClaimStatus;
import dev.maliks.rewards.conditional.ConditionalRewardService;
import dev.maliks.rewards.config.ConditionalReward;
import dev.maliks.rewards.config.RewardsSettings;
import dev.maliks.rewards.daily.DailyRewardService;
import dev.maliks.rewards.daily.JdbcStreakStore;
import dev.maliks.rewards.daily.StreakStore;
import dev.maliks.rewards.grant.EconomyBridge;
import dev.maliks.rewards.grant.NoopEconomyBridge;
import dev.maliks.rewards.grant.PaperGrantSink;
import dev.maliks.rewards.grant.VaultEconomyBridge;
import dev.maliks.rewards.listener.JoinListener;
import dev.maliks.rewards.listener.ObjectiveListener;
import dev.maliks.rewards.listener.VoteHook;
import dev.maliks.rewards.menu.RewardsMenu;
import dev.maliks.rewards.objective.JdbcObjectiveTracker;
import dev.maliks.rewards.period.DayPeriod;
import dev.maliks.rewards.placeholder.RewardsPlaceholderExpansion;
import dev.maliks.rewards.quest.QuestService;
import dev.maliks.rewards.util.GrantSink;
import dev.maliks.rewards.util.PermissionTester;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksRewards: daily streaks, condition rewards, quests and redeem codes.
 *
 * <p>
 * Built on the MaliksCore claim ledger and menu service. Money rewards are paid
 * through Vault when a provider (for example MaliksEco) is installed; commands
 * and messages always work. NuVotifier is hooked reflectively when present and
 * feeds the {@code vote} objective.
 */
public final class MaliksRewardsPlugin extends JavaPlugin {

	private MaliksAPI api;
	private RewardsSettings settings;
	private DayPeriod dayPeriod;
	private final Clock clock = Clock.systemUTC();

	private ClaimService claims;
	private MenuService menuService;
	private PermissionTester permissions;
	private EconomyBridge economy;
	private StreakStore streakStore;
	private ObjectiveTracker tracker;
	private boolean ownsTracker;

	private RewardsServiceImpl rewardsService;
	private RewardsMenu menu;
	private RewardsPlaceholderExpansion placeholderExpansion;
	private final Map<UUID, DailyStatus> dailyCache = new ConcurrentHashMap<>();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksRewards cannot run without MaliksCore.");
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
		this.settings = RewardsSettings.load(getConfig());
		this.dayPeriod = new DayPeriod(settings.zone(), settings.daily().resetHour());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("rewards", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the rewards schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.permissions = (playerId, node) -> {
			if (node == null || node.isBlank()) {
				return true;
			}
			Player player = getServer().getPlayer(playerId);
			return player != null && player.hasPermission(node);
		};
		this.economy = hookEconomy();
		this.streakStore = new JdbcStreakStore(api.storage());

		Optional<ObjectiveTracker> existing = api.services().find(ObjectiveTracker.class);
		if (existing.isPresent()) {
			this.tracker = existing.get();
			this.ownsTracker = false;
		} else {
			this.tracker = new JdbcObjectiveTracker(api.storage());
			api.services().register(ObjectiveTracker.class, tracker);
			this.ownsTracker = true;
		}

		buildServices();
		api.services().register(RewardsService.class, rewardsService);

		registerCommands();
		getServer().getPluginManager().registerEvents(new JoinListener(this), this);
		getServer().getPluginManager().registerEvents(new ObjectiveListener(this), this);
		hookNuVotifier();
		hookPlaceholderApi();

		if (!economy.available()) {
			getLogger()
					.info("No Vault economy provider detected; money rewards will be skipped until one is available.");
		}
		getLogger().info(() -> "MaliksRewards " + getPluginMeta().getVersion() + " enabled (daily: "
				+ (settings.daily().enabled() ? "on" : "off") + ", quests: " + settings.quests().size()
				+ ", conditional: " + settings.conditional().size() + ", codes: " + settings.codes().size()
				+ ", tracker: " + tracker.name() + ")");
	}

	@Override
	public void onDisable() {
		if (placeholderExpansion != null) {
			placeholderExpansion.unregister();
			placeholderExpansion = null;
		}
		if (api != null) {
			api.services().unregister(RewardsService.class);
			if (ownsTracker) {
				api.services().unregister(ObjectiveTracker.class);
			}
		}
		dailyCache.clear();
	}

	/**
	 * Reloads configuration, rebuilds the services and reloads all message files.
	 */
	public void reload() {
		reloadConfig();
		this.settings = RewardsSettings.load(getConfig());
		this.dayPeriod = new DayPeriod(settings.zone(), settings.daily().resetHour());
		buildServices();
		api.services().register(RewardsService.class, rewardsService);
		api.messages().reload();
		dailyCache.clear();
		for (Player online : Bukkit.getOnlinePlayers()) {
			refreshStatus(online.getUniqueId());
		}
	}

	private void buildServices() {
		GrantSink sink = new PaperGrantSink(this);
		DailyRewardService daily = new DailyRewardService(claims, streakStore, settings.daily(), dayPeriod, clock,
				permissions, sink);
		ConditionalRewardService conditional = new ConditionalRewardService(settings.conditional(), claims, dayPeriod,
				clock, permissions, playerId -> new PlayerConditionContext(this, playerId), sink);
		QuestService quest = new QuestService(settings.quests(), settings.questAutoClaim(), tracker, claims, dayPeriod,
				clock, permissions, sink);
		CodeService code = new CodeService(settings.codes(), claims, api.storage(), clock, permissions, sink);
		this.rewardsService = new RewardsServiceImpl(daily, quest, code, conditional);
		this.menu = new RewardsMenu(this);
	}

	private EconomyBridge hookEconomy() {
		Plugin vault = Bukkit.getPluginManager().getPlugin("Vault");
		if (vault == null) {
			return new NoopEconomyBridge();
		}
		try {
			Class.forName("net.milkbowl.vault.economy.Economy");
			return new VaultEconomyBridge();
		} catch (ClassNotFoundException | LinkageError exception) {
			getLogger().warning("Vault is present but its economy API could not be loaded.");
			return new NoopEconomyBridge();
		}
	}

	private void registerCommands() {
		RewardsCommand rewards = new RewardsCommand(this);
		setExecutor("rewards", rewards);
		PluginCommand rewardsCommand = getCommand("rewards");
		if (rewardsCommand != null) {
			rewardsCommand.setTabCompleter(rewards);
		}
		setExecutor("redeem", new RedeemCommand(this));
	}

	private void setExecutor(String name, CommandExecutor executor) {
		PluginCommand command = getCommand(name);
		if (command == null) {
			getLogger().warning("Command '" + name + "' is not declared in plugin.yml.");
			return;
		}
		command.setExecutor(executor);
	}

	private void hookNuVotifier() {
		Plugin votifier = Bukkit.getPluginManager().getPlugin("NuVotifier");
		if (votifier != null && VoteHook.register(this, votifier)) {
			getLogger().info("Hooked NuVotifier votes into the 'vote' objective.");
		}
	}

	private void hookPlaceholderApi() {
		if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
			return;
		}
		try {
			Class.forName("me.clip.placeholderapi.expansion.PlaceholderExpansion");
			this.placeholderExpansion = new RewardsPlaceholderExpansion(this);
			if (placeholderExpansion.register()) {
				getLogger().info("Registered the PlaceholderAPI expansion (%maliks_rewards_streak%).");
			} else {
				this.placeholderExpansion = null;
			}
		} catch (ClassNotFoundException | LinkageError exception) {
			getLogger().warning("PlaceholderAPI is present but its API could not be loaded.");
		}
	}

	/** Called by the join listener after the configured delay. */
	public void handleJoin(Player player) {
		claimDaily(player, false);
		for (ConditionalReward reward : conditionalService().joinRewards()) {
			conditionalService().claim(player.getUniqueId(), reward.id()).thenAccept(result -> {
				if (result.status() == ConditionalClaimStatus.CLAIMED) {
					scheduler().runSync(() -> messages().send(player, "rewards.conditional.claimed",
							Placeholder.of("reward", reward.id())));
				}
			});
		}
	}

	public void claimDaily(Player player, boolean announceAlready) {
		rewardsService().claimDaily(player.getUniqueId()).thenAccept(result -> scheduler().runSync(() -> {
			announceDaily(player, result, announceAlready);
			refreshStatus(player.getUniqueId());
		}));
	}

	public void announceDaily(Player player, DailyClaimResult result, boolean announceAlready) {
		switch (result.status()) {
			case CLAIMED -> messages().send(player, "rewards.daily.claimed", Placeholder.of("streak", result.streak()));
			case ALREADY_CLAIMED -> {
				if (announceAlready) {
					messages().send(player, "rewards.daily.already");
				}
			}
			case DISABLED -> messages().send(player, "rewards.daily.disabled");
			case NO_PERMISSION -> messages().send(player, "general.no-permission");
		}
	}

	public void claimQuest(Player player, String questId) {
		rewardsService().claimQuest(player.getUniqueId(), questId)
				.thenAccept(result -> scheduler().runSync(() -> announceQuest(player, result)));
	}

	public void announceQuest(Player player, QuestClaimResult result) {
		Placeholder quest = Placeholder.of("quest", result.questId());
		switch (result.status()) {
			case CLAIMED -> messages().send(player, "rewards.quest.claimed", quest);
			case ALREADY_CLAIMED -> messages().send(player, "rewards.quest.already", quest);
			case INCOMPLETE -> messages().send(player, "rewards.quest.incomplete", quest,
					Placeholder.of("progress", result.progress()), Placeholder.of("target", result.target()));
			case UNKNOWN -> messages().send(player, "rewards.quest.unknown", quest);
			case NO_PERMISSION -> messages().send(player, "general.no-permission");
		}
	}

	public void claimConditional(Player player, String rewardId) {
		conditionalService().claim(player.getUniqueId(), rewardId)
				.thenAccept(result -> scheduler().runSync(() -> announceConditional(player, result)));
	}

	public void announceConditional(Player player, ConditionalClaimResult result) {
		Placeholder reward = Placeholder.of("reward", result.rewardId());
		switch (result.status()) {
			case CLAIMED -> messages().send(player, "rewards.conditional.claimed", reward);
			case ALREADY_CLAIMED -> messages().send(player, "rewards.conditional.already", reward);
			case LOCKED -> messages().send(player, "rewards.conditional.locked", reward);
			case UNKNOWN -> messages().send(player, "rewards.conditional.unknown", reward);
			case NO_PERMISSION -> messages().send(player, "general.no-permission");
		}
	}

	/** Feeds a gameplay objective and announces auto-claimed quests. */
	public void addObjectiveProgress(Player player, String objective, long delta) {
		questService().addProgress(player.getUniqueId(), objective, delta).thenAccept(results -> {
			for (QuestClaimResult result : results) {
				if (result.status() == QuestClaimStatus.CLAIMED) {
					scheduler().runSync(() -> messages().send(player, "rewards.quest.claimed",
							Placeholder.of("quest", result.questId())));
				}
			}
		});
	}

	/** Removes every reward claim, streak and code use for a player. */
	public CompletableFuture<Void> resetPlayer(UUID player) {
		List<CompletableFuture<?>> futures = new ArrayList<>();
		futures.add(claims.revokeAll(player, "daily"));
		for (String id : settings.conditional().keySet()) {
			futures.add(claims.revokeAll(player, "conditional:" + id));
		}
		for (String id : settings.quests().keySet()) {
			futures.add(claims.revokeAll(player, "quest:" + id));
		}
		for (String code : settings.codes().keySet()) {
			futures.add(claims.revokeAll(player, "code:" + code));
		}
		futures.add(streakStore.reset(player));
		return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
	}

	public void refreshStatus(UUID player) {
		rewardsService().dailyStatus(player).thenAccept(status -> dailyCache.put(player, status))
				.exceptionally(failure -> null);
	}

	public DailyStatus cachedDailyStatus(UUID player) {
		return dailyCache.get(player);
	}

	public MaliksAPI api() {
		return api;
	}

	public RewardsSettings settings() {
		return settings;
	}

	public RewardsServiceImpl rewardsService() {
		return rewardsService;
	}

	public DailyRewardService dailyService() {
		return rewardsService.dailyService();
	}

	public QuestService questService() {
		return rewardsService.questService();
	}

	public CodeService codeService() {
		return rewardsService.codeService();
	}

	public ConditionalRewardService conditionalService() {
		return rewardsService.conditionalService();
	}

	public RewardsMenu menu() {
		return menu;
	}

	public MenuService menuService() {
		return menuService;
	}

	public PermissionTester permissions() {
		return permissions;
	}

	public EconomyBridge economy() {
		return economy;
	}

	public StreakStore streakStore() {
		return streakStore;
	}

	public ObjectiveTracker tracker() {
		return tracker;
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
