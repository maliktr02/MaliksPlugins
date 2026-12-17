package dev.maliks.scoreboard.values;

import dev.maliks.api.stats.StatsService;
import dev.maliks.scoreboard.economy.EconomyBridge;
import dev.maliks.scoreboard.text.SidebarPlaceholders;
import dev.maliks.scoreboard.text.SidebarPlaceholders.StatsReference;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.bukkit.entity.Player;

/**
 * Cache of the slow sidebar values: Vault balances and MaliksStats counters.
 *
 * <p>
 * {@link #refresh} is meant for an async thread; it joins on the storage and
 * economy calls there. The painting code only ever reads the last completed
 * snapshot, so a slow economy or database delays a value by one refresh cycle
 * instead of delaying the sidebar.
 */
public final class ValueSource {

	private final StatsService stats;
	private final EconomyBridge economy;
	private final Map<UUID, Map<String, String>> snapshots = new ConcurrentHashMap<>();

	public ValueSource(StatsService stats, EconomyBridge economy) {
		this.stats = stats;
		this.economy = economy;
	}

	/**
	 * Fetches every expensive value the players' frames reference.
	 *
	 * @param players
	 *            every online player with a sidebar
	 * @param framesOf
	 *            resolves the frame texts of one player's active layout
	 */
	public void refresh(Collection<Player> players, Function<Player, List<String>> framesOf) {
		for (Player player : players) {
			List<String> frames = framesOf.apply(player);
			Map<String, String> values = new HashMap<>();
			if (SidebarPlaceholders.needsBalance(frames) && economy.available()) {
				values.put("balance", balanceText(player.getUniqueId()));
			}
			for (StatsReference reference : SidebarPlaceholders.statsReferences(frames)) {
				values.put(reference.body(), statText(player.getUniqueId(), reference));
			}
			snapshots.put(player.getUniqueId(), values);
		}
	}

	/** The last completed snapshot of one player. */
	public Map<String, String> values(UUID player) {
		return snapshots.getOrDefault(player, Map.of());
	}

	/** Drops one player's cached values. */
	public void forget(UUID player) {
		snapshots.remove(player);
	}

	private String balanceText(UUID player) {
		try {
			return economy.format(economy.balance(player));
		} catch (RuntimeException failure) {
			return "-";
		}
	}

	private String statText(UUID player, StatsReference reference) {
		try {
			long value = stats.get(player, reference.counter(), reference.period()).join();
			return formatValue(reference.counter(), value);
		} catch (RuntimeException failure) {
			return "-";
		}
	}

	/** Duration counters ({@code *-seconds}) read as {@code 1h 05m}. */
	public static String formatValue(String counter, long value) {
		if (!counter.endsWith("-seconds")) {
			return Long.toString(value);
		}
		long hours = value / 3600;
		long minutes = (value % 3600) / 60;
		if (hours > 0) {
			return String.format(Locale.US, "%dh %02dm", hours, minutes);
		}
		if (minutes > 0) {
			return String.format(Locale.US, "%dm %02ds", minutes, value % 60);
		}
		return value + "s";
	}
}
