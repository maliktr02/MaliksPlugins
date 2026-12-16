package dev.maliks.teleport.teleport;

import dev.maliks.api.MaliksScheduler;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;

/**
 * Tracks warmup timers and cancels them when the player moves or takes damage.
 */
public final class WarmupManager {

	private record Pending(Location origin, MaliksScheduler.MaliksTask task) {
	}

	private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
	private final MaliksScheduler scheduler;

	public WarmupManager(MaliksScheduler scheduler) {
		this.scheduler = scheduler;
	}

	public boolean isPending(UUID player) {
		return pending.containsKey(player);
	}

	/**
	 * Starts a warmup. When {@code seconds} is zero or less the action runs
	 * immediately.
	 *
	 * @return false when the player already has a warmup running
	 */
	public boolean start(UUID player, Location origin, int seconds, Runnable action) {
		if (pending.containsKey(player)) {
			return false;
		}
		if (seconds <= 0) {
			action.run();
			return true;
		}
		MaliksScheduler.MaliksTask task = scheduler.runSyncLater(() -> {
			Pending removed = pending.remove(player);
			if (removed != null) {
				action.run();
			}
		}, seconds * 20L);
		Pending previous = pending.putIfAbsent(player, new Pending(origin.clone(), task));
		if (previous != null) {
			task.cancel();
			return false;
		}
		return true;
	}

	/** Cancels a pending warmup. */
	public boolean cancel(UUID player) {
		Pending removed = pending.remove(player);
		if (removed == null) {
			return false;
		}
		removed.task().cancel();
		return true;
	}

	/**
	 * True when the player left the origin by more than {@code tolerance} blocks.
	 */
	public boolean movedTooFar(UUID player, Location current, double tolerance) {
		Pending active = pending.get(player);
		if (active == null) {
			return false;
		}
		Location origin = active.origin();
		if (current.getWorld() == null || origin.getWorld() == null || !current.getWorld().equals(origin.getWorld())) {
			return true;
		}
		double dx = current.getX() - origin.getX();
		double dy = current.getY() - origin.getY();
		double dz = current.getZ() - origin.getZ();
		return dx * dx + dy * dy + dz * dz > tolerance * tolerance;
	}

	/** Cancels every warmup, for example while the plugin is disabling. */
	public void cancelAll() {
		for (UUID player : pending.keySet()) {
			cancel(player);
		}
	}

	public int pendingCount() {
		return pending.size();
	}
}
