package dev.maliks.rewards.listener;

import dev.maliks.rewards.MaliksRewardsPlugin;
import java.util.Locale;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;

/** Feeds quest objectives from gameplay events. */
public final class ObjectiveListener implements Listener {

	private final MaliksRewardsPlugin plugin;

	public ObjectiveListener(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(ignoreCancelled = true)
	public void onBlockBreak(BlockBreakEvent event) {
		String objective = "break." + event.getBlock().getType().name().toLowerCase(Locale.ROOT);
		plugin.addObjectiveProgress(event.getPlayer(), objective, 1);
	}

	@EventHandler(ignoreCancelled = true)
	public void onCraft(CraftItemEvent event) {
		if (!(event.getWhoClicked() instanceof Player player)) {
			return;
		}
		ItemStack result = event.getRecipe().getResult();
		if (result == null || result.getType().isAir()) {
			return;
		}
		String objective = "craft." + result.getType().name().toLowerCase(Locale.ROOT);
		plugin.addObjectiveProgress(player, objective, Math.max(1, result.getAmount()));
	}

	@EventHandler
	public void onDeath(EntityDeathEvent event) {
		Player killer = event.getEntity().getKiller();
		if (killer == null) {
			return;
		}
		String objective = "kill." + event.getEntityType().name().toLowerCase(Locale.ROOT);
		plugin.addObjectiveProgress(killer, objective, 1);
	}
}
