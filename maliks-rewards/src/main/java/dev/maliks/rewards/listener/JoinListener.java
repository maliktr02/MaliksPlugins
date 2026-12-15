package dev.maliks.rewards.listener;

import dev.maliks.rewards.MaliksRewardsPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Runs the join reward logic after the configured delay. */
public final class JoinListener implements Listener {

	private final MaliksRewardsPlugin plugin;

	public JoinListener(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent event) {
		Player player = event.getPlayer();
		plugin.refreshStatus(player.getUniqueId());
		if (!plugin.settings().autoClaimOnJoin()) {
			return;
		}
		long delay = Math.max(1, plugin.settings().joinDelayTicks());
		plugin.scheduler().runSyncLater(() -> {
			if (plugin.isEnabled() && player.isOnline()) {
				plugin.handleJoin(player);
			}
		}, delay);
	}
}
