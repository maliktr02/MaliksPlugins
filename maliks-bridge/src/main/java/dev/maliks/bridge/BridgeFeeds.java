package dev.maliks.bridge;

import dev.maliks.api.MaliksEvents.Subscription;
import dev.maliks.api.moderation.PunishmentAppliedEvent;
import dev.maliks.api.moderation.PunishmentRevokedEvent;
import dev.maliks.bridge.config.BridgeSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Wires the Core event bus and chat to the Discord forwarder.
 *
 * <p>
 * Core bus events arrive off the main thread, which suits JDA's queued sends.
 * Reload swaps settings and forwarder in place; subscriptions are rebuilt so
 * turning a feed off really unsubscribes it.
 */
public final class BridgeFeeds {

	private final MaliksBridgePlugin plugin;

	private volatile BridgeSettings settings;
	private volatile DiscordForwarder forwarder;
	private volatile List<Subscription> subscriptions = List.of();

	public BridgeFeeds(MaliksBridgePlugin plugin, BridgeSettings settings, DiscordForwarder forwarder) {
		this.plugin = plugin;
		this.settings = settings;
		this.forwarder = forwarder;
	}

	/** Subscribes according to the current settings. */
	public void start() {
		resubscribe();
	}

	/** Applies new settings and a new forwarder, rebuilding subscriptions. */
	public void update(BridgeSettings settings, DiscordForwarder forwarder) {
		this.settings = settings;
		this.forwarder = forwarder;
		resubscribe();
	}

	/** Cancels every subscription (disable). */
	public void stop() {
		for (Subscription subscription : subscriptions) {
			subscription.close();
		}
		subscriptions = List.of();
	}

	/** Current settings snapshot. */
	public BridgeSettings settings() {
		return settings;
	}

	/** Current forwarder snapshot. */
	public DiscordForwarder forwarder() {
		return forwarder;
	}

	/** Relays one in-game chat line when the chat feed is on. */
	public void onChat(Player player, String message) {
		if (!settings.chat() || message.isBlank()) {
			return;
		}
		DiscordForwarder sink = forwarder;
		if (!sink.available()) {
			return;
		}
		Map<String, String> values = new HashMap<>();
		values.put("player", player.getName());
		values.put("message", message);
		sink.send(BridgeFormat.apply(settings.formatChat(), values));
	}

	private synchronized void resubscribe() {
		stop();
		if (!settings.punishments()) {
			return;
		}
		List<Subscription> next = new ArrayList<>();
		next.add(plugin.api().events().subscribe(PunishmentAppliedEvent.class, this::onPunishmentApplied));
		next.add(plugin.api().events().subscribe(PunishmentRevokedEvent.class, this::onPunishmentRevoked));
		subscriptions = List.copyOf(next);
	}

	private void onPunishmentApplied(PunishmentAppliedEvent event) {
		DiscordForwarder sink = forwarder;
		if (!sink.available()) {
			return;
		}
		Map<String, String> values = new HashMap<>();
		values.put("actor", event.actorName());
		values.put("verb", BridgeFormat.verb(event.type()));
		values.put("target", event.targetName());
		values.put("reason", event.reason());
		values.put("duration", BridgeFormat.duration(event.expiresAt(), System.currentTimeMillis()));
		values.put("type", event.type().toLowerCase(Locale.ROOT));
		sink.send(BridgeFormat.apply(settings.formatApplied(), values));
	}

	private void onPunishmentRevoked(PunishmentRevokedEvent event) {
		DiscordForwarder sink = forwarder;
		if (!sink.available()) {
			return;
		}
		Map<String, String> values = new HashMap<>();
		values.put("actor", event.actorName());
		values.put("target", nameOf(event.target()));
		values.put("reason", event.reason());
		values.put("type", event.type().toLowerCase(Locale.ROOT));
		sink.send(BridgeFormat.apply(settings.formatRevoked(), values));
	}

	private static String nameOf(UUID target) {
		Player online = Bukkit.getPlayer(target);
		if (online != null) {
			return online.getName();
		}
		try {
			String name = Bukkit.getOfflinePlayer(target).getName();
			if (name != null && !name.isBlank()) {
				return name;
			}
		} catch (RuntimeException | LinkageError ignored) {
			// Fall through to the shortened id.
		}
		return "#" + target.toString().substring(0, 8);
	}
}
