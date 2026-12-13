package dev.maliks.opt.hopper;

import dev.maliks.opt.config.OptSettings.HopperSettings;
import dev.maliks.opt.util.OptFormat;
import java.util.UUID;
import java.util.concurrent.atomic.LongAdder;
import org.bukkit.Bukkit;
import org.bukkit.block.Hopper;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Slows hoppers down by cancelling inventory moves that happen too soon after
 * the previous transfer through the same hopper.
 *
 * <p>
 * Both directions are covered: a hopper pushing into a chest has the hopper as
 * the source inventory, while a hopper pulling from a chest has it as the
 * destination. The first hopper found owns the cooldown.
 */
public final class HopperThrottleListener implements Listener {

	private final HopperThrottle throttle;
	private final LongAdder throttledTransfers = new LongAdder();
	private volatile HopperSettings settings;

	public HopperThrottleListener(HopperSettings settings) {
		this.settings = settings;
		this.throttle = new HopperThrottle(settings.intervalTicks());
	}

	/** Replaces the settings after {@code /opt reload}. */
	public void reload(HopperSettings settings) {
		this.settings = settings;
		throttle.intervalTicks(settings.intervalTicks());
		if (!settings.enabled()) {
			throttle.clear();
		}
	}

	/** Transfers delayed since startup. */
	public long throttledTransfers() {
		return throttledTransfers.sum();
	}

	/** Hoppers currently tracked by the cooldown map. */
	public int trackedHoppers() {
		return throttle.tracked();
	}

	/** Drops every recorded transfer, e.g. on shutdown. */
	public void clear() {
		throttle.clear();
	}

	@EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
	public void onInventoryMove(InventoryMoveItemEvent event) {
		if (!settings.enabled()) {
			return;
		}
		Key key = keyOf(event.getSource().getHolder());
		if (key == null) {
			key = keyOf(event.getDestination().getHolder());
		}
		if (key == null) {
			return;
		}
		if (!throttle.allow(key.world(), key.position(), Bukkit.getCurrentTick())) {
			event.setCancelled(true);
			throttledTransfers.increment();
		}
	}

	private static Key keyOf(InventoryHolder holder) {
		if (holder instanceof Hopper hopper) {
			return new Key(hopper.getWorld().getUID(), OptFormat.blockKey(hopper.getX(), hopper.getY(), hopper.getZ()));
		}
		if (holder instanceof HopperMinecart minecart) {
			UUID uuid = minecart.getUniqueId();
			return new Key(minecart.getWorld().getUID(),
					uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits());
		}
		return null;
	}

	private record Key(UUID world, long position) {
	}
}
