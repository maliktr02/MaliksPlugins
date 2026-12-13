package dev.maliks.moderation.listener;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.PunishmentRequest;
import dev.maliks.api.moderation.PunishmentType;
import dev.maliks.moderation.command.CommandSupport;
import dev.maliks.moderation.filter.ChatFilter;
import dev.maliks.moderation.util.DurationParser;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Enforces mutes and runs the chat filter.
 *
 * <p>
 * The mute state is read from the in-memory cache, so this listener never waits
 * for the database on the chat thread.
 */
public final class ChatListener implements Listener {

	private final MaliksModerationPlugin plugin;

	public ChatListener(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onChat(AsyncChatEvent event) {
		Player player = event.getPlayer();
		UUID uuid = player.getUniqueId();

		if (plugin.service().muted(uuid)) {
			event.setCancelled(true);
			sendMuteReminder(player, uuid);
			return;
		}
		if (player.hasPermission("maliks.mod.bypass")) {
			return;
		}

		String message = PlainTextComponentSerializer.plainText().serialize(event.message());
		ChatFilter.Result result = plugin.filter().check(uuid, message, System.currentTimeMillis());
		if (result == ChatFilter.Result.ALLOWED) {
			return;
		}
		event.setCancelled(true);
		switch (result) {
			case BLOCKED_WORD -> plugin.messages().send(player, "moderation.filter.blocked-word");
			case BLOCKED_LINK -> plugin.messages().send(player, "moderation.filter.blocked-link");
			case EXCESSIVE_CAPS -> plugin.messages().send(player, "moderation.filter.caps");
			case SPAM -> {
				plugin.messages().send(player, "moderation.filter.spam");
				autoMute(player);
			}
			default -> {
				// unreachable: ALLOWED returns above
			}
		}
	}

	private void sendMuteReminder(Player player, UUID uuid) {
		Optional<Long> expiry = plugin.service().muteExpiresAt(uuid);
		String remaining = expiry.filter(value -> value != Long.MAX_VALUE).map(
				value -> DurationParser.format(Duration.ofMillis(Math.max(0L, value - System.currentTimeMillis()))))
				.orElse(plugin.messages().raw(player, "moderation.permanent"));
		plugin.messages().send(player, "moderation.mute.denied", Placeholder.of("remaining", remaining));
	}

	private void autoMute(Player player) {
		int seconds = plugin.settings().chatFilter().spamAutoMuteSeconds();
		if (seconds <= 0) {
			return;
		}
		PunishmentRequest request = new PunishmentRequest(PunishmentType.MUTE, player.getUniqueId(), player.getName(),
				CommandSupport.CONSOLE, "Chat filter", plugin.messages().raw("moderation.filter.auto-mute-reason"),
				Duration.ofSeconds(seconds));
		plugin.service().apply(request).thenAccept(punishment -> plugin.scheduler().runSync(() -> {
			plugin.notifyStaff("moderation.mute.notify", Placeholder.of("actor", "Chat filter"),
					Placeholder.of("player", player.getName()), Placeholder.of("reason", punishment.reason()),
					Placeholder.of("duration", plugin.durationText(player, Duration.ofSeconds(seconds))));
			plugin.messages().send(player, "moderation.mute.received", Placeholder.of("reason", punishment.reason()),
					Placeholder.of("duration", plugin.durationText(player, Duration.ofSeconds(seconds))));
		}));
	}
}
