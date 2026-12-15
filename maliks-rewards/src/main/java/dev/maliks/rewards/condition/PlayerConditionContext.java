package dev.maliks.rewards.condition;

import dev.maliks.rewards.MaliksRewardsPlugin;
import java.math.BigDecimal;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.Statistic;

/** Reads condition facts from a player through the plugin services. */
public final class PlayerConditionContext implements ConditionContext {

	private final MaliksRewardsPlugin plugin;
	private final UUID playerId;

	public PlayerConditionContext(MaliksRewardsPlugin plugin, UUID playerId) {
		this.plugin = plugin;
		this.playerId = playerId;
	}

	@Override
	public boolean hasPermission(String node) {
		return plugin.permissions().has(playerId, node);
	}

	@Override
	public long playtimeMinutes() {
		Player player = plugin.getServer().getPlayer(playerId);
		if (player == null) {
			return 0;
		}
		return player.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200L;
	}

	@Override
	public BigDecimal balance() {
		return plugin.economy().balance(playerId);
	}
}
