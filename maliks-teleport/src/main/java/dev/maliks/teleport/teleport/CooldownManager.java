package dev.maliks.teleport.teleport;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Per-player teleport cooldowns, kept in memory. */
public final class CooldownManager {

	private final Map<UUID, Long> until = new ConcurrentHashMap<>();
	private final LongSupplier clock;

	public CooldownManager() {
		this(System::currentTimeMillis);
	}

	public CooldownManager(LongSupplier clock) {
		this.clock = clock;
	}

	/** Remaining whole seconds, rounded up; 0 when no cooldown is active. */
	public long remainingSeconds(UUID player) {
		long deadline = until.getOrDefault(player, 0L);
		long remainingMillis = deadline - clock.getAsLong();
		if (remainingMillis <= 0L) {
			if (deadline != 0L) {
				until.remove(player, deadline);
			}
			return 0L;
		}
		return (remainingMillis + 999L) / 1000L;
	}

	public void start(UUID player, int seconds) {
		if (seconds <= 0) {
			until.remove(player);
			return;
		}
		until.put(player, clock.getAsLong() + seconds * 1000L);
	}

	public void clear(UUID player) {
		until.remove(player);
	}

	public void clearAll() {
		until.clear();
	}

	/** Drops expired entries so long-running servers do not keep stale UUIDs. */
	public void prune() {
		long now = clock.getAsLong();
		Iterator<Map.Entry<UUID, Long>> iterator = until.entrySet().iterator();
		while (iterator.hasNext()) {
			if (iterator.next().getValue() <= now) {
				iterator.remove();
			}
		}
	}
}
