package dev.maliks.stats;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.inventory.CraftItemEvent;

/**
 * Turns Bukkit activity events into counter increments.
 *
 * <p>
 * MONITOR priority, read-only: this is the suite's single activity listener and
 * every consumer (Jobs, placeholders, Scoreboard) reads its counters instead of
 * registering their own.
 */
public final class StatsListener implements Listener {

	private final MaliksStatsPlugin plugin;

	public StatsListener(MaliksStatsPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockBreak(BlockBreakEvent event) {
		if (plugin.settings().blocks()) {
			record(event.getPlayer(), CounterIds.of("block", event.getBlock().getType().name()), 1);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockPlace(BlockPlaceEvent event) {
		if (plugin.settings().places()) {
			record(event.getPlayer(), CounterIds.of("place", event.getBlock().getType().name()), 1);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onEntityDeath(EntityDeathEvent event) {
		if (!plugin.settings().kills()) {
			return;
		}
		Player killer = event.getEntity().getKiller();
		if (killer != null && !event.getEntity().equals(killer)) {
			record(killer, CounterIds.of("kill", event.getEntityType().name()), 1);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onPlayerDeath(PlayerDeathEvent event) {
		if (plugin.settings().deaths()) {
			record(event.getEntity(), CounterIds.DEATH, 1);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onFish(PlayerFishEvent event) {
		if (!plugin.settings().fishing() || event.getState() != PlayerFishEvent.State.CAUGHT_FISH
				|| !(event.getCaught() instanceof Item caught)) {
			return;
		}
		record(event.getPlayer(), CounterIds.of("fish", caught.getItemStack().getType().name()), 1);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onCraft(CraftItemEvent event) {
		if (!plugin.settings().crafting() || !(event.getWhoClicked() instanceof Player player)) {
			return;
		}
		int amount = event.getRecipe().getResult().getAmount();
		record(player, CounterIds.of("craft", event.getRecipe().getResult().getType().name()), Math.max(1, amount));
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		record(event.getPlayer(), CounterIds.JOIN, 1);
	}

	private void record(Player player, String counter, long delta) {
		plugin.engine().increment(player.getUniqueId(), counter, delta);
	}
}
