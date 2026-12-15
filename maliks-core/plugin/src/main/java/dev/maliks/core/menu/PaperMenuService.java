package dev.maliks.core.menu;

import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuClick;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.api.menu.MenuService;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;

/**
 * Paper implementation of {@link MenuService}.
 *
 * <p>
 * Every menu inventory has a {@link Holder} carrying the rendered menu. Clicks
 * and drags inside a managed menu are cancelled; a click action only runs for
 * the top inventory, so shift-clicking from the player inventory cannot trigger
 * an item by accident. A small per-player history stack backs
 * {@link MenuClick#back()}.
 */
public final class PaperMenuService implements MenuService, Listener {

	private final Plugin plugin;
	private final MaliksScheduler scheduler;
	private final Map<UUID, Deque<Menu>> history = new ConcurrentHashMap<>();

	public PaperMenuService(Plugin plugin, MaliksScheduler scheduler) {
		this.plugin = Objects.requireNonNull(plugin, "plugin");
		this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
	}

	@Override
	public Menu.Builder builder(String title) {
		return Menu.builder(MiniMessage.miniMessage().deserialize(title == null ? "" : title));
	}

	@Override
	public Menu.Builder builder(Component title) {
		return Menu.builder(title);
	}

	@Override
	public void open(Player viewer, Menu menu) {
		open(viewer, menu, null);
	}

	@Override
	public void open(Player viewer, Menu menu, Menu parent) {
		Objects.requireNonNull(viewer, "viewer");
		Objects.requireNonNull(menu, "menu");
		scheduler.runSync(() -> {
			if (!viewer.isOnline()) {
				return;
			}
			Deque<Menu> stack = new ArrayDeque<>();
			stack.push(menu);
			Deque<Menu> existing = history.get(viewer.getUniqueId());
			if (parent != null) {
				if (existing != null && !existing.isEmpty() && existing.peek() == parent) {
					stack.addAll(existing);
				} else {
					stack.add(parent);
				}
			}
			history.put(viewer.getUniqueId(), stack);
			render(viewer, menu);
		});
	}

	@Override
	public void close(Player viewer) {
		Objects.requireNonNull(viewer, "viewer");
		scheduler.runSync(() -> {
			if (viewer.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
				viewer.closeInventory();
			}
		});
	}

	@Override
	public boolean isOpen(Player viewer) {
		return viewer != null && viewer.getOpenInventory().getTopInventory().getHolder() instanceof Holder;
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
	public void onClick(InventoryClickEvent event) {
		Inventory top = event.getView().getTopInventory();
		if (!(top.getHolder() instanceof Holder holder)) {
			return;
		}
		event.setCancelled(true);
		if (event.getClickedInventory() != top) {
			return;
		}
		int slot = event.getRawSlot();
		MenuItem item = holder.menu.item(slot).orElse(null);
		if (item == null || !(event.getWhoClicked() instanceof Player viewer)) {
			return;
		}
		ClickType clickType = event.getClick();
		item.click(new Click(viewer, slot, clickType));
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
	public void onDrag(InventoryDragEvent event) {
		if (event.getView().getTopInventory().getHolder() instanceof Holder) {
			event.setCancelled(true);
		}
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent event) {
		history.remove(event.getPlayer().getUniqueId());
	}

	private void render(Player viewer, Menu menu) {
		Holder holder = new Holder(menu);
		Inventory inventory = Bukkit.createInventory(holder, menu.size(), menu.title());
		for (Map.Entry<Integer, MenuItem> entry : menu.items().entrySet()) {
			inventory.setItem(entry.getKey(), entry.getValue().icon());
		}
		holder.inventory = inventory;
		viewer.openInventory(inventory);
	}

	private final class Click implements MenuClick {

		private final Player viewer;
		private final int slot;
		private final ClickType clickType;

		private Click(Player viewer, int slot, ClickType clickType) {
			this.viewer = viewer;
			this.slot = slot;
			this.clickType = clickType;
		}

		@Override
		public Player viewer() {
			return viewer;
		}

		@Override
		public int slot() {
			return slot;
		}

		@Override
		public ClickType clickType() {
			return clickType;
		}

		@Override
		public void open(Menu menu) {
			Deque<Menu> stack = history.get(viewer.getUniqueId());
			Menu current = stack == null || stack.isEmpty() ? null : stack.peek();
			PaperMenuService.this.open(viewer, menu, current);
		}

		@Override
		public void back() {
			Deque<Menu> stack = history.get(viewer.getUniqueId());
			PaperMenuService.this.scheduler.runSync(() -> {
				if (!viewer.isOnline()) {
					return;
				}
				if (stack == null || stack.size() <= 1) {
					history.remove(viewer.getUniqueId());
					if (viewer.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
						viewer.closeInventory();
					}
					return;
				}
				stack.pop();
				history.put(viewer.getUniqueId(), stack);
				render(viewer, stack.peek());
			});
		}

		@Override
		public void close() {
			PaperMenuService.this.close(viewer);
		}
	}

	private static final class Holder implements InventoryHolder {

		private final Menu menu;
		private Inventory inventory;

		private Holder(Menu menu) {
			this.menu = menu;
		}

		@Override
		public Inventory getInventory() {
			return inventory;
		}
	}
}
