package dev.maliks.stats.placeholder;

import dev.maliks.api.stats.StatsPeriod;
import dev.maliks.stats.MaliksStatsPlugin;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI expansion: {@code %maliksstats_<counter>[_<period>]%}.
 *
 * <p>
 * Examples: {@code %maliksstats_death%}, {@code %maliksstats_block.STONE%},
 * {@code %maliksstats_playtime-seconds_week%}. Answers come from a small cache
 * that refreshes asynchronously, so a placeholder request never waits on the
 * database.
 */
public final class StatsPlaceholderExpansion extends PlaceholderExpansion {

	private record Cached(long value, long expiresAtNanos) {
	}

	private static final long CACHE_SECONDS = 5;

	private final MaliksStatsPlugin plugin;
	private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

	public StatsPlaceholderExpansion(MaliksStatsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public @NotNull String getIdentifier() {
		return "maliksstats";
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
		if (player == null) {
			return "-";
		}
		String normalized = params.toLowerCase(Locale.ROOT);
		StatsPeriod period = StatsPeriod.ALL;
		int lastUnderscore = normalized.lastIndexOf('_');
		if (lastUnderscore > 0) {
			StatsPeriod parsed = StatsPeriod.parse(normalized.substring(lastUnderscore + 1));
			if (parsed != null) {
				period = parsed;
				normalized = normalized.substring(0, lastUnderscore);
			}
		}
		String counter = dev.maliks.stats.StatsCommand.normalizeCounter(normalized);
		UUID target = player.getUniqueId();
		String key = target + "|" + counter + "|" + period.key();

		Cached cached = cache.get(key);
		long now = System.nanoTime();
		if (cached != null && cached.expiresAtNanos() > now) {
			return render(counter, cached.value());
		}
		if (cached == null) {
			refresh(key, target, counter, period);
			return "-";
		}
		refresh(key, target, counter, period);
		return render(counter, cached.value());
	}

	private void refresh(String key, UUID target, String counter, StatsPeriod period) {
		plugin.engine().get(target, counter, period).thenAccept(
				value -> cache.put(key, new Cached(value, System.nanoTime() + TimeUnit.SECONDS.toNanos(CACHE_SECONDS))))
				.exceptionally(failure -> null);
	}

	private static String render(String counter, long value) {
		return dev.maliks.stats.CounterIds.isDuration(counter)
				? dev.maliks.stats.CounterIds.formatDuration(value)
				: String.valueOf(value);
	}
}
