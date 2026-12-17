package dev.maliks.npc;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * Interaction, protection and world lifecycle handling.
 *
 * <p>
 * {@link PlayerInteractAtEntityEvent} is a subclass of
 * {@link PlayerInteractEntityEvent}, so registering only the parent handler
 * still sees left clicks; the concrete class tells the two apart.
 */
public final class NpcListener implements Listener {

	private final MaliksNpcPlugin plugin;

	public NpcListener(MaliksNpcPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(ignoreCancelled = true)
	public void onInteract(PlayerInteractEntityEvent event) {
		NpcDefinition definition = plugin.npcs().byEntity(event.getRightClicked().getUniqueId());
		if (definition == null) {
			return;
		}
		event.setCancelled(true);
		Player player = event.getPlayer();
		if (!player.hasPermission("maliks.npc.use")) {
			return;
		}
		boolean leftClick = event instanceof PlayerInteractAtEntityEvent;
		if (!plugin.npcs().trigger(player, definition, leftClick)) {
			return;
		}
		runAction(player, definition);
	}

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onManipulate(PlayerArmorStandManipulateEvent event) {
		if (plugin.npcs().byEntity(event.getRightClicked().getUniqueId()) != null) {
			event.setCancelled(true);
		}
	}

	@EventHandler(ignoreCancelled = true)
	public void onDamage(EntityDamageEvent event) {
		if (plugin.npcs().byEntity(event.getEntity().getUniqueId()) != null) {
			event.setCancelled(true);
		}
	}

	@EventHandler
	public void onWorldLoad(WorldLoadEvent event) {
		// The world is loaded; summon its NPCs on the next tick.
		plugin.api().scheduler().runSyncLater(plugin.npcs()::respawnMissing, 1L);
	}

	private void runAction(Player player, NpcDefinition definition) {
		if (definition.action() == NpcAction.NONE) {
			return;
		}
		String data = definition.data();
		if (data == null || data.isBlank()) {
			return;
		}
		String filled = data.replace("<player>", player.getName()).replace("<uuid>", player.getUniqueId().toString());
		switch (definition.action()) {
			case PLAYER :
				Bukkit.dispatchCommand(player, filled);
				break;
			case CONSOLE :
				Bukkit.dispatchCommand(Bukkit.getConsoleSender(), filled);
				break;
			case MESSAGE :
				player.sendMessage(plugin.messages().parse(filled));
				break;
			default :
				break;
		}
	}
}
