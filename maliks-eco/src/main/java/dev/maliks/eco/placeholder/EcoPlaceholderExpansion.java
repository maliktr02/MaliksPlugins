package dev.maliks.eco.placeholder;

import dev.maliks.eco.MaliksEcoPlugin;
import java.math.BigDecimal;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/** PlaceholderAPI genişletmesi: {@code %maliks_<placeholder>%}. */
public final class EcoPlaceholderExpansion extends PlaceholderExpansion {

	private final MaliksEcoPlugin plugin;

	public EcoPlaceholderExpansion(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public @NotNull String getIdentifier() {
		return "maliks";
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
	public String onRequest(OfflinePlayer player, @NotNull String params) {
		if (params.equalsIgnoreCase("currency")) {
			return plugin.settings().displayName();
		}
		if (player == null) {
			return "";
		}
		BigDecimal balance = plugin.cachedBalance(player.getUniqueId());
		return switch (params.toLowerCase(java.util.Locale.ROOT)) {
			case "balance" -> plugin.economyFormat().amount(balance);
			case "balance_raw", "balance_number" -> plugin.economyFormat().number(balance);
			default -> null;
		};
	}
}
