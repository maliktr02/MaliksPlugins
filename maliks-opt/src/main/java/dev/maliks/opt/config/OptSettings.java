package dev.maliks.opt.config;

import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * MaliksOpt configuration.
 *
 * @param entityLimits
 *            per-chunk entity caps
 * @param hopperThrottle
 *            hopper transfer cooldown
 * @param monitor
 *            tick sampling settings
 */
public record OptSettings(EntityLimitsSettings entityLimits, HopperSettings hopperThrottle, MonitorSettings monitor) {

	public static OptSettings load(FileConfiguration config) {
		EntityLimitsSettings entityLimits = new EntityLimitsSettings(config.getBoolean("entity-limits.enabled", true),
				cap(config.getInt("entity-limits.monsters", 32)), cap(config.getInt("entity-limits.animals", 24)),
				cap(config.getInt("entity-limits.water", 16)), cap(config.getInt("entity-limits.ambient", 8)),
				cap(config.getInt("entity-limits.items", 200)), cap(config.getInt("entity-limits.total", 256)),
				config.getBoolean("entity-limits.ignore-custom-spawns", true),
				config.getStringList("entity-limits.disabled-worlds").stream().filter(name -> name != null)
						.map(name -> name.toLowerCase(Locale.ROOT)).toList(),
				config.getBoolean("entity-limits.cull.enabled", false),
				Math.max(10, config.getInt("entity-limits.cull.interval-seconds", 60)),
				Math.max(1, config.getInt("entity-limits.cull.max-removals-per-cycle", 100)));

		HopperSettings hopper = new HopperSettings(config.getBoolean("hopper-throttle.enabled", true),
				Math.max(0, config.getInt("hopper-throttle.interval-ticks", 8)));

		MonitorSettings monitor = new MonitorSettings(Math.max(1, config.getInt("monitor.sample-interval-ticks", 20)),
				Math.max(1, config.getInt("monitor.window-samples", 15)));

		return new OptSettings(entityLimits, hopper, monitor);
	}

	/** Turns a negative or zero configured cap into "unlimited" ({@code -1}). */
	private static int cap(int value) {
		return value <= 0 ? -1 : value;
	}

	/**
	 * Per-chunk entity limits.
	 *
	 * @param enabled
	 *            enforce the limits at all
	 * @param monsters
	 *            hostile mobs per chunk; {@code -1} disables the cap
	 * @param animals
	 *            passive animals per chunk
	 * @param water
	 *            water creatures per chunk
	 * @param ambient
	 *            ambient creatures such as bats per chunk
	 * @param items
	 *            dropped item entities per chunk
	 * @param total
	 *            combined cap over every tracked group
	 * @param ignoreCustomSpawns
	 *            let plugin-driven spawns ({@code SpawnReason.CUSTOM}) bypass the
	 *            caps
	 * @param disabledWorlds
	 *            lower-case world names where the limits do not apply
	 * @param cullEnabled
	 *            periodically remove entities above the caps
	 * @param cullIntervalSeconds
	 *            seconds between cull passes
	 * @param cullMaxRemovalsPerCycle
	 *            upper bound on removals per pass, to keep a single tick short
	 */
	public record EntityLimitsSettings(boolean enabled, int monsters, int animals, int water, int ambient, int items,
			int total, boolean ignoreCustomSpawns, List<String> disabledWorlds, boolean cullEnabled,
			int cullIntervalSeconds, int cullMaxRemovalsPerCycle) {
	}

	/**
	 * Hopper throttle settings.
	 *
	 * @param enabled
	 *            slow hoppers down at all
	 * @param intervalTicks
	 *            minimum ticks between two transfers through one hopper
	 */
	public record HopperSettings(boolean enabled, int intervalTicks) {
	}

	/**
	 * Tick sampling settings.
	 *
	 * @param sampleIntervalTicks
	 *            how often TPS and MSPT are sampled
	 * @param windowSamples
	 *            number of samples kept for the average and peak
	 */
	public record MonitorSettings(int sampleIntervalTicks, int windowSamples) {
	}
}
