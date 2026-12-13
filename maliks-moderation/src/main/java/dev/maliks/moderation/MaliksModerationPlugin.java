package dev.maliks.moderation;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.moderation.api.Punishment;
import dev.maliks.moderation.api.PunishmentService;
import dev.maliks.moderation.command.BanCommand;
import dev.maliks.moderation.command.CommandSupport;
import dev.maliks.moderation.command.HistoryCommand;
import dev.maliks.moderation.command.KickCommand;
import dev.maliks.moderation.command.ModCommand;
import dev.maliks.moderation.command.MuteCommand;
import dev.maliks.moderation.command.UnbanCommand;
import dev.maliks.moderation.command.UnmuteCommand;
import dev.maliks.moderation.command.WarnCommand;
import dev.maliks.moderation.command.WarningsCommand;
import dev.maliks.moderation.config.ModerationSettings;
import dev.maliks.moderation.filter.ChatFilter;
import dev.maliks.moderation.listener.ChatListener;
import dev.maliks.moderation.listener.PlayerConnectionListener;
import dev.maliks.moderation.punishment.JdbcPunishmentService;
import dev.maliks.moderation.util.DurationParser;
import java.time.Duration;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksModeration: punishments, chat filtering and player history.
 *
 * <p>
 * Uses the MaliksCore services for storage, messages, events and scheduling.
 * The plugin refuses to start without Core, because a punishment that cannot be
 * stored would leave staff without an audit trail.
 */
public final class MaliksModerationPlugin extends JavaPlugin {

	private MaliksAPI api;
	private ModerationSettings settings;
	private PunishmentService punishmentService;
	private ChatFilter chatFilter;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksModeration cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = ModerationSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("moderation", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the moderation schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.punishmentService = new JdbcPunishmentService(api.storage(), api.events(), settings.serverName(),
				getLogger());
		api.services().register(PunishmentService.class, punishmentService);
		this.chatFilter = createFilter();

		registerCommands();
		getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this), this);
		getServer().getPluginManager().registerEvents(new ChatListener(this), this);

		getLogger().info(() -> "MaliksModeration " + getPluginMeta().getVersion() + " enabled (server: "
				+ settings.serverName() + ", chat filter: " + (settings.chatFilter().enabled() ? "on" : "off") + ")");
	}

	@Override
	public void onDisable() {
		if (api != null && punishmentService != null) {
			api.services().unregister(PunishmentService.class);
		}
		if (chatFilter != null) {
			chatFilter.clear();
		}
	}

	/** Reloads configuration, the chat filter and every message file. */
	public void reload() {
		reloadConfig();
		this.settings = ModerationSettings.load(getConfig());
		if (chatFilter != null) {
			chatFilter.clear();
		}
		this.chatFilter = createFilter();
		api.messages().reload();
	}

	private ChatFilter createFilter() {
		return new ChatFilter(settings.chatFilter(), problem -> getLogger().warning(problem));
	}

	private void registerCommands() {
		setExecutor("ban", new BanCommand(this, false));
		setExecutor("tempban", new BanCommand(this, true));
		setExecutor("unban", new UnbanCommand(this));
		setExecutor("mute", new MuteCommand(this, false));
		setExecutor("tempmute", new MuteCommand(this, true));
		setExecutor("unmute", new UnmuteCommand(this));
		setExecutor("kick", new KickCommand(this));
		setExecutor("warn", new WarnCommand(this));
		setExecutor("warnings", new WarningsCommand(this));
		setExecutor("history", new HistoryCommand(this));
		ModCommand mod = new ModCommand(this);
		setExecutor("mod", mod);
		PluginCommand modCommand = getCommand("mod");
		if (modCommand != null) {
			modCommand.setTabCompleter(mod);
		}
	}

	private void setExecutor(String name, CommandExecutor executor) {
		PluginCommand command = getCommand(name);
		if (command == null) {
			getLogger().warning("Command '" + name + "' is not declared in plugin.yml.");
			return;
		}
		command.setExecutor(executor);
		if (executor instanceof TabCompleter completer) {
			command.setTabCompleter(completer);
		}
	}

	/** Sends a message to every online holder of {@code maliks.mod.notify}. */
	public void notifyStaff(String key, Placeholder... placeholders) {
		if (!settings.notifyStaff()) {
			return;
		}
		for (Player player : Bukkit.getOnlinePlayers()) {
			if (!player.hasPermission("maliks.mod.notify")) {
				continue;
			}
			messages().send(player, key, placeholders);
		}
	}

	/** Localized text for a duration; {@code null} means permanent. */
	public String durationText(Duration duration) {
		return duration == null ? messages().raw("moderation.permanent") : DurationParser.format(duration);
	}

	/** Localized status of a stored punishment. */
	public String statusText(Punishment punishment) {
		if (punishment.revoked()) {
			return messages().raw("moderation.revoked");
		}
		if (punishment.expired(System.currentTimeMillis())) {
			return messages().raw("moderation.expired");
		}
		return messages().raw("moderation.active");
	}

	public MaliksAPI api() {
		return api;
	}

	public ModerationSettings settings() {
		return settings;
	}

	public PunishmentService service() {
		return punishmentService;
	}

	public ChatFilter filter() {
		return chatFilter;
	}

	public MaliksScheduler scheduler() {
		return api.scheduler();
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
