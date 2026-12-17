package dev.maliks.bridge;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.bridge.config.BridgeSettings;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksBridge: Discord feeds through DiscordSRV, never a bot token of its own.
 *
 * <p>
 * The suite deliberately does not talk to Discord directly. DiscordSRV owns the
 * bot connection, the channel mapping and the user linking; this module only
 * subscribes to the Core event bus (punishments applied and revoked) and to
 * chat, and forwards formatted lines to a DiscordSRV channel. Without
 * DiscordSRV every feed stays silently idle, so the module is safe to ship in
 * the default jar set.
 */
public final class MaliksBridgePlugin extends JavaPlugin {

	private MaliksAPI api;
	private BridgeSettings settings;
	private DiscordForwarder forwarder;
	private BridgeFeeds feeds;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksBridge cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = BridgeSettings.load(getConfig());
		api.messages().register(this);

		this.forwarder = Forwarders.create(settings.channel(), this);
		this.feeds = new BridgeFeeds(this, settings, forwarder);
		this.feeds.start();

		getServer().getPluginManager().registerEvents(new BridgeListener(this), this);
		registerCommands();

		getLogger().info(() -> "MaliksBridge " + getPluginMeta().getVersion() + " enabled");
		if (forwarder.available()) {
			getLogger().info("Feeding Discord channel '" + forwarder.channelName() + "' via DiscordSRV.");
		} else {
			getLogger().log(Level.INFO, "No usable DiscordSRV found; feeds stay off.");
		}
	}

	@Override
	public void onDisable() {
		if (feeds != null) {
			feeds.stop();
		}
	}

	/** Reloads configuration, re-picks the forwarder and rebuilds the feeds. */
	public void reload() {
		reloadConfig();
		this.settings = BridgeSettings.load(getConfig());
		this.forwarder = Forwarders.create(settings.channel(), this);
		this.feeds.update(settings, forwarder);
		api.messages().reload();
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public BridgeSettings settings() {
		return settings;
	}

	public DiscordForwarder forwarder() {
		return forwarder;
	}

	public BridgeFeeds feeds() {
		return feeds;
	}

	// ------------------------------------------------------------------ wiring

	private void registerCommands() {
		PluginCommand bridge = getCommand("bridge");
		if (bridge != null) {
			BridgeCommand executor = new BridgeCommand(this);
			bridge.setExecutor(executor);
			bridge.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'bridge' is not declared in plugin.yml.");
		}
	}
}
