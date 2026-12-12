package dev.maliks.api;

/**
 * Entry point of the MaliksPlugins ecosystem on a running server.
 *
 * <p>
 * Any module reaches this interface through the Bukkit service registry:
 *
 * <pre>{@code
 * MaliksAPI api = Bukkit.getServicesManager().load(MaliksAPI.class);
 * }</pre>
 */
public interface MaliksAPI {

	/** Ecosystem version, e.g. {@code 1.0.0}. */
	String version();

	/** Cross-module service sharing. */
	MaliksServices services();

	/** Type-safe, asynchronous event channel. */
	MaliksEvents events();

	/** Scheduler abstraction that works on Paper and Folia. */
	MaliksScheduler scheduler();

	/** MiniMessage-based, localizable message service. */
	MaliksMessages messages();

	/** Asynchronous database access. */
	MaliksStorage storage();
}
