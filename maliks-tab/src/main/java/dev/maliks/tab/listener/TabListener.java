package dev.maliks.tab.listener;

import dev.maliks.tab.MaliksTabPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Sends the tab list to joiners right away and cleans up team entries on quit.
 */
public final class TabListener implements Listener {

	private final MaliksTabPlugin plugin;

	public TabListener(MaliksTabPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onJoin(PlayerJoinEvent event) {
		plugin.onPlayerJoin(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.onPlayerQuit(event.getPlayer().getName());
	}
}
