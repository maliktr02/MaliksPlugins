package dev.maliks.stats.config;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 */
public final class StatsSettings {

	private final boolean blocks;
	private final boolean places;
	private final boolean kills;
	private final boolean deaths;
	private final boolean fishing;
	private final boolean crafting;
	private final boolean playtime;
	private final long flushSeconds;
	private final long playtimeTickSeconds;
	private final int overviewCounters;
	private final int leaderboardLimit;
	private final int retentionDays;

	private StatsSettings(boolean blocks, boolean places, boolean kills, boolean deaths, boolean fishing,
			boolean crafting, boolean playtime, long flushSeconds, long playtimeTickSeconds, int overviewCounters,
			int leaderboardLimit, int retentionDays) {
		this.blocks = blocks;
		this.places = places;
		this.kills = kills;
		this.deaths = deaths;
		this.fishing = fishing;
		this.crafting = crafting;
		this.playtime = playtime;
		this.flushSeconds = flushSeconds;
		this.playtimeTickSeconds = playtimeTickSeconds;
		this.overviewCounters = overviewCounters;
		this.leaderboardLimit = leaderboardLimit;
		this.retentionDays = retentionDays;
	}

	/** Reads and clamps the module configuration. */
	public static StatsSettings load(ConfigurationSection config) {
		return new StatsSettings(config.getBoolean("tracking.blocks", true), config.getBoolean("tracking.places", true),
				config.getBoolean("tracking.kills", true), config.getBoolean("tracking.deaths", true),
				config.getBoolean("tracking.fishing", true), config.getBoolean("tracking.crafting", true),
				config.getBoolean("tracking.playtime", true), clamp(config.getLong("flush-seconds", 10), 1, 300),
				clamp(config.getLong("playtime-tick-seconds", 60), 5, 3600),
				(int) clamp(config.getLong("overview-counters", 10), 1, 50),
				(int) clamp(config.getLong("leaderboard-limit", 10), 1, 100),
				(int) clamp(config.getLong("retention-days", 90), 0, 36500));
	}

	private static long clamp(long value, long min, long max) {
		return Math.max(min, Math.min(max, value));
	}

	public boolean blocks() {
		return blocks;
	}

	public boolean places() {
		return places;
	}

	public boolean kills() {
		return kills;
	}

	public boolean deaths() {
		return deaths;
	}

	public boolean fishing() {
		return fishing;
	}

	public boolean crafting() {
		return crafting;
	}

	public boolean playtime() {
		return playtime;
	}

	/** Seconds between buffered increments and the database. */
	public long flushSeconds() {
		return flushSeconds;
	}

	/** Seconds added per online, unpaused player per playtime tick. */
	public long playtimeTickSeconds() {
		return playtimeTickSeconds;
	}

	/** Counters listed on /stats [player]. */
	public int overviewCounters() {
		return overviewCounters;
	}

	/** Rows listed by /stats top when no limit is given. */
	public int leaderboardLimit() {
		return leaderboardLimit;
	}

	/** Age after which expired day/week/month buckets are purged; 0 keeps all. */
	public int retentionDays() {
		return retentionDays;
	}
}
