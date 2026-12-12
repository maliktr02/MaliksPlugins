package dev.maliks.api;

import java.util.Optional;

/**
 * Lets modules share services without depending on each other directly.
 *
 * <p>
 * Services are registered by their class key. If a module is absent,
 * {@link #find(Class)} returns empty; this lets optional integrations be
 * checked safely.
 */
public interface MaliksServices {

	/**
	 * Registers a service. An existing registration of the same type is
	 * overwritten.
	 *
	 * @throws IllegalArgumentException
	 *             if the service is {@code null}
	 */
	<T> void register(Class<T> type, T service);

	/** Removes the registration. Returns silently if none exists. */
	<T> void unregister(Class<T> type);

	<T> Optional<T> find(Class<T> type);

	/**
	 * Returns the service, or throws {@link IllegalStateException} if absent.
	 *
	 * <p>
	 * Should only be used where the service's presence is guaranteed.
	 */
	default <T> T require(Class<T> type) {
		return find(type)
				.orElseThrow(() -> new IllegalStateException("Required service is not registered: " + type.getName()));
	}

	boolean isRegistered(Class<?> type);
}
