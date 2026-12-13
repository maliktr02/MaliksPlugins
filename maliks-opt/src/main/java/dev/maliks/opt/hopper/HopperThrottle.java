package dev.maliks.opt.hopper;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-hopper transfer cooldown.
 *
 * <p>
 * The throttle is deliberately small and allocation-free in the hot path: one
 * map lookup per inventory move and one entry per hopper that moved recently.
 * Entries older than the cooldown are pruned once the map grows large, so a
 * server cannot leak memory through hoppers that no longer exist.
 */
public final class HopperThrottle {

	private static final int PRUNE_THRESHOLD = 4096;

	private final Map<Key, Long> lastMove = new ConcurrentHashMap<>();
	private volatile int intervalTicks;

	public HopperThrottle(int intervalTicks) {
		this.intervalTicks = Math.max(0, intervalTicks);
	}

	/**
	 * Decides whether the hopper may move an item now and records the transfer.
	 *
	 * @param world
	 *            world of the hopper
	 * @param position
	 *            packed block position, or the entity UUID for hopper minecarts
	 * @param currentTick
	 *            current server tick
	 * @return {@code true} when the move is allowed
	 */
	public boolean allow(UUID world, long position, long currentTick) {
		int interval = intervalTicks;
		if (interval <= 0) {
			return true;
		}
		Key key = new Key(world, position);
		Long last = lastMove.get(key);
		if (last != null && currentTick >= last && currentTick - last < interval) {
			return false;
		}
		lastMove.put(key, currentTick);
		if (lastMove.size() > PRUNE_THRESHOLD) {
			prune(currentTick);
		}
		return true;
	}

	/** Changes the cooldown without losing the recorded transfers. */
	public void intervalTicks(int intervalTicks) {
		this.intervalTicks = Math.max(0, intervalTicks);
	}

	/** Number of hoppers tracked since the last prune. */
	public int tracked() {
		return lastMove.size();
	}

	/** Forgets every recorded transfer. */
	public void clear() {
		lastMove.clear();
	}

	private void prune(long currentTick) {
		lastMove.entrySet().removeIf(entry -> currentTick >= entry.getValue()
				&& currentTick - entry.getValue() > Math.max(intervalTicks, 1) * 4L);
	}

	/**
	 * World plus packed block position; a record keeps equals and hashCode free.
	 */
	private record Key(UUID world, long position) {
	}
}
