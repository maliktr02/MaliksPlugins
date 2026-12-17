package dev.maliks.afk;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.entity.Player;

/**
 * Reports every kind of player input to the AFK engine. Movement only counts
 * once the player actually travelled the configured distance, so turning around
 * or jump-spamming in place does not keep a player "active".
 */
public final class AfkListener implements Listener {

	private final MaliksAFKPlugin plugin;

	public AfkListener(MaliksAFKPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onJoin(PlayerJoinEvent event) {
		plugin.activity(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		plugin.forgetIdle(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onMove(PlayerMoveEvent event) {
		double distance = event.getFrom().getWorld().equals(event.getTo().getWorld())
				? event.getFrom().distanceSquared(event.getTo())
				: Double.MAX_VALUE;
		if (distance < plugin.settings().moveThresholdSquared()) {
			return; // turning around or jump-spamming in place keeps the player idle
		}
		plugin.activity(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onCommand(PlayerCommandPreprocessEvent event) {
		plugin.activity(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onChat(AsyncChatEvent event) {
		plugin.activity(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onInteract(PlayerInteractEvent event) {
		plugin.activity(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onDamage(EntityDamageEvent event) {
		if (event.getEntity() instanceof Player player) {
			plugin.activity(player.getUniqueId());
		}
	}
}
