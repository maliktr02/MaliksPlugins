package dev.maliks.core.inventory;

import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.inventory.VirtualInventoryService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Paper implementation of {@link VirtualInventoryService}.
 *
 * <p>
 * Each window is a plain chest inventory carrying a {@link Holder} that owns
 * the close callback. Clicks and drags are deliberately not cancelled so
 * vanilla item movement works, and the contents are only ever handed to the
 * callback once: whichever of close, quit or shutdown reaches the session first
 * wins and removes it from the map.
 */
public final class PaperVirtualInventoryService implements VirtualInventoryService, Listener {

	private final MaliksScheduler scheduler;
	private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

	public PaperVirtualInventoryService(MaliksScheduler scheduler) {
		this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
	}

	@Override
	public void open(Player viewer, String title, int size, List<ItemStack> initial,
			Consumer<List<ItemStack>> onClose) {
		open(viewer, MiniMessage.miniMessage().deserialize(title == null ? "" : title), size, initial, onClose);
	}

	@Override
	public void open(Player viewer, Component title, int size, List<ItemStack> initial,
			Consumer<List<ItemStack>> onClose) {
		Objects.requireNonNull(viewer, "viewer");
		Objects.requireNonNull(title, "title");
		Objects.requireNonNull(onClose, "onClose");
		if (size % 9 != 0 || size < 9 || size > 54) {
			throw new IllegalArgumentException("size must be a multiple of 9 between 9 and 54, got " + size);
		}
		scheduler.runSync(() -> {
			if (!viewer.isOnline()) {
				onClose.accept(copyOf(initial, size));
				return;
			}
			flush(viewer.getUniqueId());
			Holder holder = new Holder();
			Inventory inventory = Bukkit.createInventory(holder, size, title);
			applyInitial(inventory, initial);
			holder.inventory = inventory;
			sessions.put(viewer.getUniqueId(), new Session(inventory, onClose));
			viewer.openInventory(inventory);
		});
	}

	@Override
	public boolean isOpen(Player viewer) {
		return viewer != null && viewer.getOpenInventory().getTopInventory().getHolder() instanceof Holder;
	}

	/**
	 * Flushes every still-open window; called while the server is shutting down.
	 */
	public void shutdown() {
		for (UUID player : List.copyOf(sessions.keySet())) {
			flush(player);
		}
	}

	@EventHandler
	public void onClose(InventoryCloseEvent event) {
		if (event.getInventory().getHolder() instanceof Holder) {
			flush(event.getPlayer().getUniqueId());
		}
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent event) {
		// The close event normally fires first; this is the safety net.
		flush(event.getPlayer().getUniqueId());
	}

	private void flush(UUID player) {
		Session session = sessions.remove(player);
		if (session == null || !session.flushed.compareAndSet(false, true)) {
			return;
		}
		List<ItemStack> contents = snapshot(session.inventory);
		Player online = Bukkit.getPlayer(player);
		if (online != null && online.getOpenInventory().getTopInventory() == session.inventory) {
			online.closeInventory();
		}
		session.onClose.accept(contents);
	}

	private static void applyInitial(Inventory inventory, List<ItemStack> initial) {
		if (initial == null) {
			return;
		}
		for (int slot = 0; slot < Math.min(initial.size(), inventory.getSize()); slot++) {
			ItemStack item = initial.get(slot);
			inventory.setItem(slot, item == null ? null : item.clone());
		}
	}

	private static List<ItemStack> snapshot(Inventory inventory) {
		List<ItemStack> contents = new ArrayList<>(inventory.getSize());
		for (ItemStack item : inventory.getContents()) {
			contents.add(item == null || item.getType() == Material.AIR ? new ItemStack(Material.AIR) : item.clone());
		}
		return contents;
	}

	private static List<ItemStack> copyOf(List<ItemStack> initial, int size) {
		List<ItemStack> contents = new ArrayList<>(size);
		for (int slot = 0; slot < size; slot++) {
			ItemStack item = initial == null || slot >= initial.size() ? null : initial.get(slot);
			contents.add(item == null || item.getType() == Material.AIR ? new ItemStack(Material.AIR) : item.clone());
		}
		return contents;
	}

	private static final class Session {

		private final Inventory inventory;
		private final Consumer<List<ItemStack>> onClose;
		private final AtomicBoolean flushed = new AtomicBoolean();

		private Session(Inventory inventory, Consumer<List<ItemStack>> onClose) {
			this.inventory = inventory;
			this.onClose = onClose;
		}
	}

	private static final class Holder implements InventoryHolder {

		private Inventory inventory;

		@Override
		public Inventory getInventory() {
			return inventory;
		}
	}
}
