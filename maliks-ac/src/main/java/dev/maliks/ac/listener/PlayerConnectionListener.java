package dev.maliks.ac.listener;

import dev.maliks.ac.MaliksAcPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/** Drops all per-player state when a player leaves, so the maps stay small. */
public final class PlayerConnectionListener implements Listener {

	private final MaliksAcPlugin plugin;

	public PlayerConnectionListener(MaliksAcPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.forget(event.getPlayer().getUniqueId());
	}
}
