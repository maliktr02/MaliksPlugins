package dev.maliks.scoreboard.listener;

import dev.maliks.scoreboard.MaliksScoreboardPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Hands every joiner a sidebar and cleans up after quitters. */
public final class ScoreboardListener implements Listener {

	private final MaliksScoreboardPlugin plugin;

	public ScoreboardListener(MaliksScoreboardPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onJoin(PlayerJoinEvent event) {
		plugin.sidebar().provision(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.sidebar().forget(event.getPlayer().getUniqueId());
	}
}
