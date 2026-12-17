package dev.maliks.afk.config;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 *
 * <p>
 * All values are clamped to sane bounds so a typo degrades the module instead
 * of breaking it.
 */
public final class AfkSettings {

	private static final long MIN_TIMEOUT_SECONDS = 30;
	private static final long MAX_TIMEOUT_SECONDS = 86_400;
	private static final long MIN_INTERVAL_TICKS = 10;
	private static final long MAX_INTERVAL_TICKS = 200;

	private final long timeoutMillis;
	private final long checkIntervalTicks;
	private final double moveThresholdSquared;
	private final boolean broadcast;
	private final boolean soundEnabled;
	private final String sound;
	private final double volume;
	private final double pitch;

	private AfkSettings(long timeoutMillis, long checkIntervalTicks, double moveThresholdSquared, boolean broadcast,
			boolean soundEnabled, String sound, double volume, double pitch) {
		this.timeoutMillis = timeoutMillis;
		this.checkIntervalTicks = checkIntervalTicks;
		this.moveThresholdSquared = moveThresholdSquared;
		this.broadcast = broadcast;
		this.soundEnabled = soundEnabled;
		this.sound = sound;
		this.volume = volume;
		this.pitch = pitch;
	}

	/** Reads, validates and clamps the module configuration. */
	public static AfkSettings load(ConfigurationSection config) {
		long timeout = clamp(config.getLong("timeout-seconds", 300), MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS);
		long interval = clamp(config.getLong("check-interval-ticks", 20), MIN_INTERVAL_TICKS, MAX_INTERVAL_TICKS);
		double threshold = clamp(config.getDouble("move-threshold-blocks", 1.0), 0.1, 64.0);
		boolean broadcast = config.getBoolean("announcements.broadcast", true);
		boolean soundEnabled = config.getBoolean("announcements.sound", true);
		String sound = config.getString("announcements.sound-id", "entity.enderman.teleport");
		if (sound == null || sound.isBlank()) {
			sound = "entity.enderman.teleport";
		}
		double volume = clamp(config.getDouble("announcements.volume", 0.5), 0, 1);
		double pitch = clamp(config.getDouble("announcements.pitch", 0.8), 0.5, 2);
		return new AfkSettings(timeout * 1000, interval, threshold * threshold, broadcast, soundEnabled, sound, volume,
				pitch);
	}

	private static long clamp(long value, long min, long max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	public long timeoutMillis() {
		return timeoutMillis;
	}

	public long checkIntervalTicks() {
		return checkIntervalTicks;
	}

	/** Squared block distance a player must move to count as activity. */
	public double moveThresholdSquared() {
		return moveThresholdSquared;
	}

	public boolean broadcast() {
		return broadcast;
	}

	public boolean soundEnabled() {
		return soundEnabled;
	}

	public String sound() {
		return sound;
	}

	public double volume() {
		return volume;
	}

	public double pitch() {
		return pitch;
	}
}
