package dev.maliks.perms.listener;

import dev.maliks.perms.MaliksPermsPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Injects the permissible on join and loads the player row. */
public final class PlayerListener implements Listener {

	private final MaliksPermsPlugin plugin;

	public PlayerListener(MaliksPermsPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.LOWEST)
	public void onJoin(PlayerJoinEvent event) {
		plugin.handleJoin(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.injector().restore(event.getPlayer());
	}
}
