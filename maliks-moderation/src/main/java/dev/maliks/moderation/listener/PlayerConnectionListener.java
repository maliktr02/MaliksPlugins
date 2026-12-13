package dev.maliks.moderation.listener;

import dev.maliks.api.Placeholder;
import dev.maliks.moderation.MaliksModerationPlugin;
import dev.maliks.api.moderation.Punishment;
import dev.maliks.moderation.util.DurationParser;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Blocks banned players at login and keeps the mute cache warm.
 *
 * <p>
 * The ban lookup runs on the async pre-login thread, so it never affects tick
 * timing. When the database cannot be reached the player is allowed in and the
 * error is logged: a storage outage should not lock everybody out.
 */
public final class PlayerConnectionListener implements Listener {

	private static final long LOOKUP_TIMEOUT_SECONDS = 10L;

	private final MaliksModerationPlugin plugin;

	public PlayerConnectionListener(MaliksModerationPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.LOWEST)
	public void onPreLogin(AsyncPlayerPreLoginEvent event) {
		UUID uuid = event.getUniqueId();
		try {
			Optional<Punishment> ban = plugin.service().activeBan(uuid).get(LOOKUP_TIMEOUT_SECONDS, TimeUnit.SECONDS);
			if (ban.isEmpty()) {
				return;
			}
			Punishment punishment = ban.get();
			event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
					plugin.messages().get("moderation.ban.denied", Placeholder.of("reason", punishment.reason()),
							Placeholder.of("duration", remaining(punishment)), Placeholder.of("id", punishment.id())));
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			plugin.getLogger().log(Level.WARNING, "Interrupted while checking the ban of " + uuid, exception);
		} catch (ExecutionException | TimeoutException exception) {
			plugin.getLogger().log(Level.SEVERE,
					"Could not check whether " + uuid + " is banned; the player is allowed in", exception);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		plugin.service().refreshMute(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		UUID uuid = event.getPlayer().getUniqueId();
		plugin.filter().forget(uuid);
		plugin.service().invalidateMute(uuid);
	}

	private String remaining(Punishment punishment) {
		if (punishment.expiresAt() == null) {
			return plugin.messages().raw("moderation.permanent");
		}
		long millis = Math.max(0L, punishment.expiresAt() - System.currentTimeMillis());
		return DurationParser.format(Duration.ofMillis(millis));
	}
}
