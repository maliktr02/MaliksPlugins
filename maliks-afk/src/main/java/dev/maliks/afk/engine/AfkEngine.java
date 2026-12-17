package dev.maliks.afk.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Pure idle bookkeeping: who was active when, who is currently away, and which
 * transitions happened on the last check.
 *
 * <p>
 * The engine knows nothing about Bukkit; the caller injects the clock and
 * receives every enter/exit through a {@link Sink}, which makes the whole
 * policy unit-testable.
 */
public final class AfkEngine {

	/** Notified on every state transition, with the player that changed. */
	public interface Sink {

		void onEnter(UUID player);

		void onExit(UUID player);
	}

	private final Map<UUID, Long> lastActivity = new ConcurrentHashMap<>();
	private final Set<UUID> away = ConcurrentHashMap.newKeySet();
	private final Predicate<UUID> bypass;
	private final Sink sink;

	/**
	 * @param bypass
	 *            players matching it are never marked automatically (manual toggles
	 *            still work)
	 * @param sink
	 *            transition listener
	 */
	public AfkEngine(Predicate<UUID> bypass, Sink sink) {
		this.bypass = bypass;
		this.sink = sink;
	}

	/** Starts tracking a player as active right now. */
	public void track(UUID player, long nowMillis) {
		lastActivity.put(player, nowMillis);
	}

	/** Stops tracking a player; reports a pending away state as exit. */
	public void forget(UUID player, long nowMillis) {
		lastActivity.remove(player);
		if (away.remove(player)) {
			sink.onExit(player);
		}
	}

	/** Records input; returns true when this input ended an AFK state. */
	public boolean activity(UUID player, long nowMillis) {
		lastActivity.put(player, nowMillis);
		if (away.remove(player)) {
			sink.onExit(player);
			return true;
		}
		return false;
	}

	/** Manual toggle; returns true when the player is now away. */
	public boolean toggle(UUID player, long nowMillis) {
		if (away.remove(player)) {
			sink.onExit(player);
			return false;
		}
		lastActivity.put(player, nowMillis);
		away.add(player);
		sink.onEnter(player);
		return true;
	}

	/** Marks every idle player as away; returns how many transitioned. */
	public int tick(long nowMillis, long timeoutMillis) {
		List<UUID> idle = new ArrayList<>();
		for (Map.Entry<UUID, Long> entry : lastActivity.entrySet()) {
			UUID player = entry.getKey();
			if (!away.contains(player) && !bypass.test(player) && nowMillis - entry.getValue() >= timeoutMillis) {
				idle.add(player);
			}
		}
		for (UUID player : idle) {
			away.add(player);
			sink.onEnter(player);
		}
		return idle.size();
	}

	/** True while the player is away. */
	public boolean isAfk(UUID player) {
		return away.contains(player);
	}

	/** The tracked players currently away; a snapshot. */
	public Set<UUID> awayPlayers() {
		return Set.copyOf(away);
	}
}
