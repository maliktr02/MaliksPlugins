package dev.maliks.ac.check;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Counts distinct attack targets inside a sliding window.
 *
 * <p>
 * Hitting one mob repeatedly is normal. Hitting five different entities inside
 * a few hundred milliseconds is not possible without rotating the camera, which
 * is what the check measures.
 */
public final class AuraTracker {

	private final Map<UUID, Deque<Attack>> attacks = new HashMap<>();

	/**
	 * Records an attack.
	 *
	 * @return number of distinct targets inside the window, including this one
	 */
	public synchronized int record(UUID player, int targetId, long now, int windowMs) {
		Deque<Attack> window = attacks.computeIfAbsent(player, ignored -> new ArrayDeque<>());
		window.addLast(new Attack(targetId, now));
		long cutoff = now - Math.max(1, windowMs);
		while (!window.isEmpty() && window.peekFirst().timestamp() < cutoff) {
			window.removeFirst();
		}
		Set<Integer> targets = new HashSet<>();
		for (Attack attack : window) {
			targets.add(attack.targetId());
		}
		return targets.size();
	}

	/** Distinct targets inside the window without recording a new attack. */
	public synchronized int targets(UUID player, long now, int windowMs) {
		Deque<Attack> window = attacks.get(player);
		if (window == null) {
			return 0;
		}
		long cutoff = now - Math.max(1, windowMs);
		Set<Integer> targets = new HashSet<>();
		for (Attack attack : window) {
			if (attack.timestamp() >= cutoff) {
				targets.add(attack.targetId());
			}
		}
		return targets.size();
	}

	/** Forgets a player, e.g. on quit. */
	public synchronized void clear(UUID player) {
		attacks.remove(player);
	}

	/** Forgets every player, e.g. on reload. */
	public synchronized void clearAll() {
		attacks.clear();
	}

	private record Attack(int targetId, long timestamp) {
	}
}
