package dev.maliks.ac.check;

import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.api.Violation;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player violation levels, decay and recent history.
 *
 * <p>
 * The manager is Paper-free, so the level rules are covered by unit tests. It
 * never stores unbounded data: history keeps the newest 500 entries and player
 * maps are cleared on quit or reset.
 */
public final class ViolationManager {

	private static final int HISTORY_LIMIT = 500;

	private final Map<UUID, Map<CheckType, Entry>> levels = new HashMap<>();
	private final Deque<Violation> history = new ArrayDeque<>();

	/**
	 * Records a violation.
	 *
	 * @param decaySeconds
	 *            idle seconds after which the level restarts at zero
	 * @return the level after this violation
	 */
	public synchronized int record(UUID player, String playerName, CheckType check, String detail, long now,
			int decaySeconds) {
		Map<CheckType, Entry> playerLevels = levels.computeIfAbsent(player, ignored -> new EnumMap<>(CheckType.class));
		Entry previous = playerLevels.get(check);
		int level = 0;
		if (previous != null && now - previous.timestamp() <= decaySeconds * 1000L) {
			level = previous.level();
		}
		level++;
		playerLevels.put(check, new Entry(level, now));
		history.addLast(new Violation(player, playerName, check, detail, level, now));
		while (history.size() > HISTORY_LIMIT) {
			history.removeFirst();
		}
		return level;
	}

	/** Current level of one check, honouring the decay window. */
	public synchronized int level(UUID player, CheckType check, long now, int decaySeconds) {
		Map<CheckType, Entry> playerLevels = levels.get(player);
		if (playerLevels == null) {
			return 0;
		}
		Entry entry = playerLevels.get(check);
		if (entry == null || now - entry.timestamp() > decaySeconds * 1000L) {
			return 0;
		}
		return entry.level();
	}

	/** Recent violations of a player, newest first. */
	public synchronized List<Violation> recent(UUID player, int limit) {
		int capped = Math.max(1, limit);
		List<Violation> result = new ArrayList<>();
		var iterator = history.descendingIterator();
		while (iterator.hasNext() && result.size() < capped) {
			Violation violation = iterator.next();
			if (violation.player().equals(player)) {
				result.add(violation);
			}
		}
		return result;
	}

	/** Forgets every level and history entry of a player. */
	public synchronized void reset(UUID player) {
		levels.remove(player);
		history.removeIf(violation -> violation.player().equals(player));
	}

	/** Total violations recorded since startup, useful in diagnostics. */
	public synchronized int total() {
		return history.size();
	}

	private record Entry(int level, long timestamp) {
	}
}
