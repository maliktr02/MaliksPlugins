package dev.maliks.rewards.placeholder;

import dev.maliks.rewards.MaliksRewardsPlugin;
import dev.maliks.rewards.api.DailyStatus;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** PlaceholderAPI expansion: streak and daily availability. */
public final class RewardsPlaceholderExpansion extends PlaceholderExpansion {

	private final MaliksRewardsPlugin plugin;

	public RewardsPlaceholderExpansion(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public @NotNull String getIdentifier() {
		return "maliks_rewards";
	}

	@Override
	public @NotNull String getAuthor() {
		return "maliks";
	}

	@Override
	public @NotNull String getVersion() {
		return plugin.getPluginMeta().getVersion();
	}

	@Override
	public boolean persist() {
		return true;
	}

	@Override
	public String onPlaceholderRequest(Player player, @NotNull String params) {
		if (player == null) {
			return null;
		}
		DailyStatus status = plugin.cachedDailyStatus(player.getUniqueId());
		return switch (params.toLowerCase(java.util.Locale.ROOT)) {
			case "streak" -> String.valueOf(status == null ? 0 : status.streak());
			case "daily_claimed" -> String.valueOf(status != null && status.claimedToday());
			case "daily_available" -> String.valueOf(status == null || !status.claimedToday());
			default -> null;
		};
	}
}
