package dev.maliks.opt.api;

/**
 * Runtime view of the MaliksOpt performance tooling.
 *
 * <p>
 * Resolve it from the service registry when another module wants the same
 * numbers that {@code /opt status} prints:
 *
 * <pre>{@code
 * OptService opt = api.services().find(OptService.class).orElse(null);
 * if (opt != null) {
 * 	double[] tps = opt.tps();
 * }
 * }</pre>
 *
 * <p>
 * All methods are safe to call from the main thread. {@link #loadedEntities()}
 * walks every loaded world, so treat it as a diagnostic call and not something
 * to poll every tick.
 */
public interface OptService {

	/** TPS for the last 1, 5 and 15 minutes. */
	double[] tps();

	/** Average tick time in milliseconds over the configured sample window. */
	double averageMspt();

	/** Highest tick time in milliseconds over the configured sample window. */
	double peakMspt();

	/** Entity spawns rejected by the per-chunk limits since startup. */
	long blockedSpawns();

	/** Hopper transfers delayed by the throttle since startup. */
	long throttledHopperTransfers();

	/** Number of hoppers currently tracked by the throttle. */
	int trackedHoppers();

	/** Are the per-chunk entity limits active? */
	boolean entityLimitsEnabled();

	/** Is the hopper throttle active? */
	boolean hopperThrottleEnabled();

	/** Entities currently loaded, across every world; {@code 0} on Folia. */
	long loadedEntities();

	/** Chunks currently loaded, across every world; {@code 0} on Folia. */
	long loadedChunks();
}
