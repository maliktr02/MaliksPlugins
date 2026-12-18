package dev.maliks.jobs.listener;

import dev.maliks.jobs.MaliksJobsPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Loads and persists job data around the player life cycle. */
public final class JobsListener implements Listener {

	private final MaliksJobsPlugin plugin;

	public JobsListener(MaliksJobsPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		plugin.handleJoin(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.handleQuit(event.getPlayer());
	}
}
