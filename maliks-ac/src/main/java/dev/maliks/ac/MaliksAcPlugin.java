package dev.maliks.ac;

import dev.maliks.ac.api.AcService;
import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.api.Violation;
import dev.maliks.ac.check.AuraTracker;
import dev.maliks.ac.check.ClickTracker;
import dev.maliks.ac.check.SpeedTracker;
import dev.maliks.ac.check.ViolationManager;
import dev.maliks.ac.command.AcCommand;
import dev.maliks.ac.config.AcSettings;
import dev.maliks.ac.listener.CombatListener;
import dev.maliks.ac.listener.MovementListener;
import dev.maliks.ac.listener.PlayerConnectionListener;
import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.Placeholder;
import dev.maliks.api.moderation.PunishmentRequest;
import dev.maliks.api.moderation.PunishmentService;
import dev.maliks.api.moderation.PunishmentType;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksAC: lightweight movement and combat checks with optional auto-punish.
 *
 * <p>
 * The checks run on the Bukkit event bus, so no packet library is required. The
 * module works without MaliksModeration; when the punishment service is
 * present, violations above the configured threshold can be punished
 * automatically.
 */
public final class MaliksAcPlugin extends JavaPlugin implements AcService {

	private static final UUID SYSTEM_ACTOR = new UUID(0L, 0L);
	private static final String SYSTEM_NAME = "MaliksAC";
	private static final long TELEPORT_GRACE_MS = 1000L;

	private MaliksAPI api;
	private volatile AcSettings settings;
	private final ViolationManager levels = new ViolationManager();
	private final ClickTracker clicks = new ClickTracker();
	private final AuraTracker aura = new AuraTracker();
	private volatile SpeedTracker speed;
	private final Map<UUID, Long> teleports = new ConcurrentHashMap<>();
	private final Set<UUID> alertsOff = ConcurrentHashMap.newKeySet();
	private final Set<UUID> punishing = ConcurrentHashMap.newKeySet();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksAC cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = AcSettings.load(getConfig());
		this.speed = new SpeedTracker(settings.speed().maxBlocksPerTick(), settings.speed().minConsecutiveMoves());
		api.messages().register(this);

		getServer().getPluginManager().registerEvents(new CombatListener(this), this);
		getServer().getPluginManager().registerEvents(new MovementListener(this), this);
		getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this), this);

		AcCommand command = new AcCommand(this);
		PluginCommand acCommand = getCommand("ac");
		if (acCommand == null) {
			getLogger().warning("Command 'ac' is not declared in plugin.yml.");
		} else {
			acCommand.setExecutor(command);
			acCommand.setTabCompleter(command);
		}

		api.services().register(AcService.class, this);

		getLogger().info(() -> "MaliksAC " + getPluginMeta().getVersion() + " enabled (checks: "
				+ (settings.enabled() ? "on" : "off") + ", auto-punish: "
				+ (settings.violations().autoPunish() ? "on" : "off") + ")");
	}

	@Override
	public void onDisable() {
		if (api != null) {
			api.services().unregister(AcService.class);
		}
		teleports.clear();
		alertsOff.clear();
	}

	/** Reloads configuration, the trackers and every message file. */
	public void reload() {
		reloadConfig();
		this.settings = AcSettings.load(getConfig());
		this.speed = new SpeedTracker(settings.speed().maxBlocksPerTick(), settings.speed().minConsecutiveMoves());
		this.clicks.clearAll();
		this.aura.clearAll();
		api.messages().reload();
	}

	/**
	 * Records a violation, alerts staff and applies the optional punishment.
	 *
	 * @return the violation level after this flag
	 */
	public int flag(Player player, CheckType check, String detail) {
		AcSettings.ViolationSettings violationSettings = settings.violations();
		int level = levels.record(player.getUniqueId(), player.getName(), check, detail, System.currentTimeMillis(),
				violationSettings.decaySeconds());
		notifyStaff(player, check, detail, level);
		if (violationSettings.autoPunish() && level >= violationSettings.autoPunishAfter()) {
			punish(player, check, level, violationSettings);
		}
		return level;
	}

	private void notifyStaff(Player player, CheckType check, String detail, int level) {
		for (Player viewer : Bukkit.getOnlinePlayers()) {
			if (!viewer.hasPermission("maliks.ac.notify") || !alertsEnabled(viewer.getUniqueId())) {
				continue;
			}
			messages().send(viewer, "ac.alert", Placeholder.of("player", player.getName()),
					Placeholder.of("check", check.key()), Placeholder.of("detail", detail),
					Placeholder.of("level", level));
		}
	}

	private void punish(Player player, CheckType check, int level, AcSettings.ViolationSettings violationSettings) {
		PunishmentService punishment = api.services().find(PunishmentService.class).orElse(null);
		if (punishment == null) {
			getLogger().warning(
					() -> "Auto-punish skipped for " + player.getName() + ": MaliksModeration is not installed.");
			return;
		}
		// One pending punishment per player: the level only resets once the
		// punishment is stored, so flags arriving in between must not stack.
		if (!punishing.add(player.getUniqueId())) {
			return;
		}
		String reason = violationSettings.autoPunishReason().replace("{check}", check.key()).replace("{level}",
				Integer.toString(level));
		Duration duration = violationSettings.autoPunishDurationMinutes() > 0
				? Duration.ofMinutes(violationSettings.autoPunishDurationMinutes())
				: null;
		PunishmentRequest request = new PunishmentRequest(violationSettings.autoPunishType(), player.getUniqueId(),
				player.getName(), SYSTEM_ACTOR, SYSTEM_NAME, reason, duration);

		punishment.apply(request).whenComplete((stored, error) -> {
			if (error != null) {
				punishing.remove(player.getUniqueId());
				getLogger().warning(
						"Could not apply the automatic punishment for " + player.getName() + ": " + error.getMessage());
				return;
			}
			// The level restarts, so the next punishment needs the same number of
			// flags again instead of firing on every following hit.
			api.scheduler().runSync(() -> {
				punishing.remove(player.getUniqueId());
				resetViolations(player.getUniqueId());
				if (violationSettings.autoPunishType() == PunishmentType.BAN
						|| violationSettings.autoPunishType() == PunishmentType.KICK) {
					if (player.isOnline()) {
						player.kick(messages().get(player, "ac.punished.auto", Placeholder.of("check", check.key())));
					}
				}
			});
		});
	}

	/** Is the world excluded from every check? */
	public boolean isDisabledWorld(String worldName) {
		return settings.disabledWorlds().contains(worldName.toLowerCase(Locale.ROOT));
	}

	/** Records a teleport, so the moves right after it are not flagged. */
	public void markTeleport(UUID player) {
		teleports.put(player, System.currentTimeMillis());
	}

	/** Was the player teleported within the grace period? */
	public boolean recentlyTeleported(UUID player) {
		Long at = teleports.get(player);
		return at != null && System.currentTimeMillis() - at < TELEPORT_GRACE_MS;
	}

	/** Drops all per-player state, e.g. on quit. */
	public void forget(UUID player) {
		speed.clear(player);
		clicks.clear(player);
		aura.clear(player);
		teleports.remove(player);
	}

	@Override
	public double tps() {
		return Bukkit.getTPS()[0];
	}

	@Override
	public int violations(UUID player, CheckType check) {
		return levels.level(player, check, System.currentTimeMillis(), settings.violations().decaySeconds());
	}

	@Override
	public List<Violation> recentViolations(UUID player, int limit) {
		return levels.recent(player, limit);
	}

	@Override
	public boolean alertsEnabled(UUID player) {
		return !alertsOff.contains(player);
	}

	@Override
	public void setAlertsEnabled(UUID player, boolean enabled) {
		if (enabled) {
			alertsOff.remove(player);
		} else {
			alertsOff.add(player);
		}
	}

	@Override
	public void resetViolations(UUID player) {
		levels.reset(player);
	}

	/** Total violations recorded since startup. */
	public int totalViolations() {
		return levels.total();
	}

	public AcSettings settings() {
		return settings;
	}

	public ClickTracker clicks() {
		return clicks;
	}

	public AuraTracker aura() {
		return aura;
	}

	public SpeedTracker speed() {
		return speed;
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
