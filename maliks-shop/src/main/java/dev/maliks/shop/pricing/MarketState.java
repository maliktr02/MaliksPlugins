package dev.maliks.shop.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory market counters (bought and sold units per item).
 *
 * <p>
 * Price lookups and menu rendering must never wait on the database, so the
 * counters live here and are written through asynchronously. Losing a trade
 * during a crash only shifts a price slightly.
 */
public final class MarketState {

	private final Map<String, long[]> counters = new ConcurrentHashMap<>();

	/** Replaces the whole state with a storage snapshot. */
	public void loadAll(Map<String, long[]> snapshot) {
		counters.clear();
		snapshot.forEach((item, value) -> counters.put(item, new long[]{value[0], value[1]}));
	}

	/** Bought units minus sold units; 0 for unknown items. */
	public long net(String item) {
		long[] value = counters.get(item);
		return value == null ? 0 : value[0] - value[1];
	}

	/** Applies one trade to the in-memory counters. */
	public void apply(String item, long boughtDelta, long soldDelta) {
		counters.compute(item, (key, value) -> {
			long[] current = value == null ? new long[2] : value;
			current[0] = Math.max(0, current[0] + boughtDelta);
			current[1] = Math.max(0, current[1] + soldDelta);
			return current;
		});
	}

	/** Drops one item's counters (admin price reset). */
	public void reset(String item) {
		counters.remove(item);
	}

	/** Drops every counter. */
	public void resetAll() {
		counters.clear();
	}

	/** Snapshot for storage write-through. */
	public Map<String, long[]> snapshot() {
		Map<String, long[]> copy = new HashMap<>();
		counters.forEach((item, value) -> copy.put(item, new long[]{value[0], value[1]}));
		return copy;
	}

	/**
	 * Pulls every counter toward zero by multiplying the net position.
	 *
	 * @return the new counters as {@code item -> {bought, sold}} so storage can
	 *         follow the same decay
	 */
	public Map<String, long[]> decay(BigDecimal multiplier) {
		Map<String, long[]> updated = new HashMap<>();
		counters.forEach((item, value) -> {
			long net = value[0] - value[1];
			long decayed = BigDecimal.valueOf(net).multiply(multiplier).setScale(0, RoundingMode.DOWN).longValue();
			long[] next = decayed >= 0 ? new long[]{decayed, 0} : new long[]{0, -decayed};
			counters.put(item, next);
			updated.put(item, next);
		});
		return updated;
	}
}
