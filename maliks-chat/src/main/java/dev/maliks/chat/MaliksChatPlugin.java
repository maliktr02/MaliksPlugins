package dev.maliks.chat;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.Migration;
import dev.maliks.api.perms.PermsService;
import dev.maliks.chat.config.ChatSettings;
import dev.maliks.chat.storage.ChatRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksChat: channels, per-group formats and mentions.
 *
 * <p>
 * The module rewrites the vanilla chat event instead of cancelling it, so the
 * MaliksModeration filter runs first, the MaliksBridge relay keeps relaying
 * exactly one final line per message, and no packets or NMS are involved.
 * Channel state is one small table; everything hot runs from memory.
 */
public final class MaliksChatPlugin extends JavaPlugin {

	private MaliksAPI api;
	private ChatSettings settings;
	private ChatRepository repository;
	private volatile PermsService perms;
	private volatile Sound mentionSound;
	private final ConcurrentHashMap<UUID, String> activeChannels = new ConcurrentHashMap<>();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksChat cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = ChatSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("chat", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the chat schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new ChatRepository(api.storage());
		refreshReferences();

		getServer().getPluginManager().registerEvents(new ChatListener(this), this);
		registerCommands();

		getLogger().info(() -> "MaliksChat " + getPluginMeta().getVersion() + " enabled");
	}

	/** Reloads configuration and messages; the Perms link is re-resolved. */
	public void reload() {
		reloadConfig();
		this.settings = ChatSettings.load(getConfig());
		api.messages().reload();
		refreshReferences();
	}

	private void refreshReferences() {
		this.perms = api.services().find(PermsService.class).orElse(null);
		this.mentionSound = ChatListener.resolveSound(settings.mentions().sound());
		if (this.mentionSound == null) {
			getLogger().warning("Unknown mention sound '" + settings.mentions().sound() + "'; mentions stay silent.");
		}
	}

	private void registerCommands() {
		PluginCommand chat = getCommand("chat");
		if (chat != null) {
			ChatCommand executor = new ChatCommand(this);
			chat.setExecutor(executor);
			chat.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'chat' is not declared in plugin.yml.");
		}
	}

	// ----------------------------------------------------------------- channel

	/** The channel the player's messages go to; never null. */
	public ChatSettings.Channel channelOf(UUID player) {
		String id = activeChannels.get(player);
		ChatSettings.Channel channel = id == null ? null : settings.channel(id).orElse(null);
		return channel == null ? settings.defaultChannel() : channel;
	}

	/** Joins the player to a channel in memory and in storage. */
	public void joinChannel(UUID player, String channelId) {
		activeChannels.put(player, channelId);
		repository.set(player, channelId).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not store the chat channel of " + player, failure);
			return null;
		});
	}

	/** Applies the stored channel after login; the default stays until then. */
	public void loadStoredChannel(UUID player) {
		activeChannels.put(player, settings.defaultChannel().id());
		repository.find(player).thenAccept(stored -> {
			if (stored != null && settings.channel(stored).isPresent()) {
				activeChannels.put(player, stored);
			}
		}).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not load the chat channel of " + player, failure);
			return null;
		});
	}

	/** Drops the in-memory channel of a quitting player. */
	public void forget(UUID player) {
		activeChannels.remove(player);
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public ChatSettings settings() {
		return settings;
	}

	public ChatRepository repository() {
		return repository;
	}

	/** The MaliksPerms link, or {@code null} when the module is absent. */
	public PermsService perms() {
		return perms;
	}

	/** The resolved mention sound, or {@code null} when silent. */
	public Sound mentionSound() {
		return mentionSound;
	}

	/** Renders a trusted MiniMessage string (prefixes, channel displays). */
	public net.kyori.adventure.text.Component parseMini(String miniMessage) {
		return api.messages().parse(miniMessage);
	}
}
