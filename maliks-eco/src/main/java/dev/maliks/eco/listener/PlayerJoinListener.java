package dev.maliks.eco.listener;

import dev.maliks.eco.MaliksEcoPlugin;
import java.util.UUID;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Creates the economy account when a player joins and refreshes the cached
 * balance.
 */
public final class PlayerJoinListener implements Listener {

	private final MaliksEcoPlugin plugin;

	public PlayerJoinListener(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		UUID uuid = event.getPlayer().getUniqueId();
		String currency = plugin.settings().currency();
		plugin.economy().ensureAccount(uuid, currency).thenCompose(ignored -> plugin.economy().balance(uuid, currency))
				.thenAccept(balance -> plugin.cacheBalance(uuid, balance));
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.cacheBalance(event.getPlayer().getUniqueId(), null);
	}
}
