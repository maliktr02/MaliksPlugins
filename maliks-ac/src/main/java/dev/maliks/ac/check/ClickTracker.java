package dev.maliks.ac.check;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Sliding-window attack counter, one window per player. */
public final class ClickTracker {

	private final Map<UUID, Deque<Long>> clicks = new HashMap<>();

	/**
	 * Records an attack and returns the number of attacks inside the window,
	 * including this one.
	 */
	public synchronized int record(UUID player, long now, int windowMs) {
		Deque<Long> window = clicks.computeIfAbsent(player, ignored -> new ArrayDeque<>());
		window.addLast(now);
		prune(window, now, windowMs);
		return window.size();
	}

	/** Attacks inside the window without recording a new one. */
	public synchronized int clicks(UUID player, long now, int windowMs) {
		Deque<Long> window = clicks.get(player);
		if (window == null) {
			return 0;
		}
		prune(window, now, windowMs);
		return window.size();
	}

	/** Forgets a player, e.g. on quit. */
	public synchronized void clear(UUID player) {
		clicks.remove(player);
	}

	/** Forgets every player, e.g. on reload. */
	public synchronized void clearAll() {
		clicks.clear();
	}

	private static void prune(Deque<Long> window, long now, int windowMs) {
		long cutoff = now - Math.max(1, windowMs);
		while (!window.isEmpty() && window.peekFirst() < cutoff) {
			window.removeFirst();
		}
	}
}
