package dev.maliks.ac.check;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Consecutive-move speed tracker.
 *
 * <p>
 * A single fast move is normal: knockback, a slime block, an ice slide. The
 * tracker only reports when the configured number of consecutive eligible moves
 * all exceed the limit, which is what separates a speed hack from one lucky
 * tick.
 */
public final class SpeedTracker {

	private final Map<UUID, Integer> streaks = new HashMap<>();
	private final double maxBlocksPerMove;
	private final int minConsecutiveMoves;

	public SpeedTracker(double maxBlocksPerMove, int minConsecutiveMoves) {
		this.maxBlocksPerMove = Math.max(0.0, maxBlocksPerMove);
		this.minConsecutiveMoves = Math.max(1, minConsecutiveMoves);
	}

	/**
	 * Records one move.
	 *
	 * @param player
	 *            moving player
	 * @param distance
	 *            horizontal distance in blocks
	 * @param eligible
	 *            whether the move counts (on ground, not in a vehicle, …)
	 * @return {@code true} when the streak reached the threshold
	 */
	public synchronized boolean check(UUID player, double distance, boolean eligible) {
		if (!eligible) {
			streaks.remove(player);
			return false;
		}
		int streak = streaks.getOrDefault(player, 0);
		if (distance <= maxBlocksPerMove) {
			streaks.remove(player);
			return false;
		}
		streak++;
		if (streak >= minConsecutiveMoves) {
			streaks.remove(player);
			return true;
		}
		streaks.put(player, streak);
		return false;
	}

	/** Current streak, for diagnostics. */
	public synchronized int streak(UUID player) {
		return streaks.getOrDefault(player, 0);
	}

	/** Forgets a player, e.g. on quit. */
	public synchronized void clear(UUID player) {
		streaks.remove(player);
	}
}
