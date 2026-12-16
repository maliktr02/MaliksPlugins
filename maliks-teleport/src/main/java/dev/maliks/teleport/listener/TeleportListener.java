package dev.maliks.teleport.listener;

import dev.maliks.teleport.MaliksTeleportPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Cancels warmups on movement, damage and teleports, and clears player state on
 * quit.
 */
public final class TeleportListener implements Listener {

	private final MaliksTeleportPlugin plugin;

	public TeleportListener(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
	public void onMove(PlayerMoveEvent event) {
		if (!plugin.settings().teleport().cancelOnMove()) {
			return;
		}
		Player player = event.getPlayer();
		if (event.getTo() == null || !plugin.warmup().isPending(player.getUniqueId())) {
			return;
		}
		if (plugin.warmup().movedTooFar(player.getUniqueId(), event.getTo(),
				plugin.settings().teleport().moveTolerance())) {
			cancel(player);
		}
	}

	@EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
	public void onDamage(EntityDamageEvent event) {
		if (!plugin.settings().teleport().cancelOnDamage()) {
			return;
		}
		if (event.getEntity() instanceof Player player && plugin.warmup().isPending(player.getUniqueId())) {
			cancel(player);
		}
	}

	@EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
	public void onTeleport(PlayerTeleportEvent event) {
		Player player = event.getPlayer();
		if (plugin.warmup().isPending(player.getUniqueId())) {
			cancel(player);
		}
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent event) {
		plugin.warmup().cancel(event.getPlayer().getUniqueId());
		plugin.requests().removePlayer(event.getPlayer().getUniqueId());
	}

	private void cancel(Player player) {
		if (plugin.warmup().cancel(player.getUniqueId())) {
			plugin.messages().send(player, "teleport.warmup-cancelled");
		}
	}
}
