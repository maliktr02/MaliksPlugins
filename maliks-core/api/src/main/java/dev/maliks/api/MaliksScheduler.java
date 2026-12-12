package dev.maliks.api;

import java.util.concurrent.TimeUnit;

/**
 * Scheduler that behaves the same on Paper and Folia.
 *
 * <p>
 * On Paper, region schedulers are delegated to the main thread; on Folia, real
 * region schedulers are used. As long as modules use this interface, they run
 * on both platforms.
 */
public interface MaliksScheduler {

	/** Runs immediately on the main thread. */
	MaliksTask runSync(Runnable task);

	/** Runs after a delay on the main thread (ticks). */
	MaliksTask runSyncLater(Runnable task, long delayTicks);

	/** Runs periodically on the main thread (ticks). */
	MaliksTask runSyncTimer(Runnable task, long delayTicks, long periodTicks);

	/** Runs immediately on the asynchronous pool. */
	MaliksTask runAsync(Runnable task);

	/** Runs after a delay on the asynchronous pool. */
	MaliksTask runAsyncLater(Runnable task, long delay, TimeUnit unit);

	/** Runs periodically on the asynchronous pool. */
	MaliksTask runAsyncTimer(Runnable task, long delay, long period, TimeUnit unit);

	/** Is the server Folia? */
	boolean isFolia();

	/** Cancellable task handle. */
	interface MaliksTask {

		/** Cancels the task. Calling it multiple times is safe. */
		void cancel();

		boolean isCancelled();
	}
}
