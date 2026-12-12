package dev.maliks.api;

import java.util.function.Consumer;

/**
 * Type-safe event channel between modules.
 *
 * <p>
 * Events are delivered asynchronously by default, so the main server thread is
 * never burdened. Work that must run on the main thread should be scheduled on
 * the listener side via {@link MaliksScheduler#runSync(Runnable)}.
 */
public interface MaliksEvents {

	/** Publishes the event. Returns silently if there are no listeners. */
	void publish(Object event);

	/**
	 * Registers a listener for the given type (and its subtypes).
	 *
	 * @return subscription used to cancel the registration
	 */
	<T> Subscription subscribe(Class<T> type, Consumer<T> handler);

	/** Ends the subscription. Calling it multiple times is safe. */
	interface Subscription extends AutoCloseable {
		@Override
		void close();
	}
}
