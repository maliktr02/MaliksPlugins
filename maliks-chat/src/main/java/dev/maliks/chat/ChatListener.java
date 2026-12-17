package dev.maliks.chat;

import dev.maliks.api.perms.PermissionContext;
import dev.maliks.api.perms.PermsService;
import dev.maliks.chat.config.ChatSettings.Channel;
import dev.maliks.chat.format.ChatFormat;
import dev.maliks.chat.mention.MentionScanner;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Rewrites every chat line into the sender's active channel.
 *
 * <p>
 * The event is never cancelled: the recipient list is narrowed to the channel
 * audience and the view message is replaced with the formatted line. Keeping
 * the event alive means later listeners (MaliksBridge's MONITOR relay) and any
 * future addon still observe exactly one chat event with the final text, and
 * the earlier MaliksModeration filter (LOW priority) keeps running untouched.
 */
public final class ChatListener implements Listener {

	private final MaliksChatPlugin plugin;

	public ChatListener(MaliksChatPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onChat(AsyncChatEvent event) {
		Player sender = event.getPlayer();
		Channel channel = plugin.channelOf(sender.getUniqueId());
		if (!sender.hasPermission(channel.permission())) {
			// The permission was revoked since the channel was joined.
			channel = plugin.settings().defaultChannel();
		}

		String text = PlainTextComponentSerializer.plainText().serialize(event.originalMessage());
		Component view = ChatFormat.render(channel.formatFor(groupOf(sender)), prefixOf(sender), suffixOf(sender),
				sender.getName(), plugin.messages().parse(channel.display()), text);

		event.viewers().clear();
		for (Player online : Bukkit.getOnlinePlayers()) {
			if (canSee(sender, online, channel)) {
				event.viewers().add(online);
			}
		}
		event.renderer((source, displayName, message, viewer) -> view);

		if (plugin.settings().mentions().enabled()) {
			notifyMentions(sender, text);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		plugin.loadStoredChannel(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.forget(event.getPlayer().getUniqueId());
	}

	// ---------------------------------------------------------------- delivery

	private static boolean canSee(Player sender, Player viewer, Channel channel) {
		if (viewer.equals(sender)) {
			return true;
		}
		if (!viewer.hasPermission(channel.permission())) {
			return false;
		}
		if (channel.radius() <= 0) {
			return true;
		}
		return viewer.getWorld().equals(sender.getWorld())
				&& viewer.getLocation().distanceSquared(sender.getLocation()) <= channel.radius() * channel.radius();
	}

	// ---------------------------------------------------------------- mentions

	private void notifyMentions(Player sender, String text) {
		List<String> names = MentionScanner.names(text);
		if (names.isEmpty()) {
			return;
		}
		List<Player> mentioned = new ArrayList<>();
		for (String name : names) {
			for (Player online : Bukkit.getOnlinePlayers()) {
				if (online.getName().toLowerCase(Locale.ROOT).equals(name) && !online.equals(sender)
						&& !mentioned.contains(online)) {
					mentioned.add(online);
					break;
				}
			}
		}
		if (mentioned.isEmpty()) {
			return;
		}
		Sound sound = plugin.mentionSound();
		if (sound == null) {
			return;
		}
		plugin.api().scheduler().runSync(() -> {
			for (Player player : mentioned) {
				player.playSound(player.getLocation(), sound, (float) plugin.settings().mentions().volume(),
						(float) plugin.settings().mentions().pitch());
			}
		});
	}

	// ------------------------------------------------------------------ groups

	private String groupOf(Player player) {
		PermsService perms = plugin.perms();
		return perms == null ? "default" : perms.primaryGroup(player.getUniqueId());
	}

	private Component prefixOf(Player player) {
		PermsService perms = plugin.perms();
		if (perms == null) {
			return Component.empty();
		}
		return perms.prefix(player.getUniqueId(), PermissionContext.EMPTY).map(plugin::parseMini)
				.orElseGet(Component::empty);
	}

	private Component suffixOf(Player player) {
		PermsService perms = plugin.perms();
		if (perms == null) {
			return Component.empty();
		}
		return perms.suffix(player.getUniqueId(), PermissionContext.EMPTY).map(plugin::parseMini)
				.orElseGet(Component::empty);
	}

	// Sound lookup lives on the plugin so the resolved Sound is cached across
	// messages.
	static Sound resolveSound(String id) {
		String key = id.toLowerCase(Locale.ROOT);
		if (!key.contains(":")) {
			key = "minecraft:" + key;
		}
		return Registry.SOUNDS.get(NamespacedKey.fromString(key));
	}
}
