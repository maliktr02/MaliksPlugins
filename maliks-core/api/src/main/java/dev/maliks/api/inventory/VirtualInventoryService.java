package dev.maliks.api.inventory;

import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Opens virtual inventories where vanilla item movement is allowed.
 *
 * <p>
 * Unlike the click-only chest menus of {@link dev.maliks.api.menu.MenuService
 * MenuService}, an inventory opened through this service behaves like an ender
 * chest: players take items out and put items in freely, and the service hands
 * the final contents back to the caller when the window closes. The inventory
 * itself never exists in the world, so hoppers, mobs and explosions can never
 * touch it.
 *
 * <p>
 * MaliksCore provides the implementation; consumers look it up with
 * {@code api.services().require(VirtualInventoryService.class)}. Open and close
 * always run on the main thread, the contents snapshot handed to the close
 * handler is a copy owned by the caller (one entry per slot, {@code null}
 * normalized to {@link org.bukkit.Material#AIR AIR}), and the handler fires
 * exactly once per open — including logouts and server shutdowns, so items can
 * never be lost in a forgotten window.
 *
 * <p>
 * A player can view one virtual inventory at a time; opening a second closes
 * the first and fires its handler first. Callers persist whatever they like
 * from the snapshot; the service keeps nothing after the handler runs.
 */
public interface VirtualInventoryService {

	/**
	 * Opens a virtual inventory with a MiniMessage title and the given number of
	 * slots (a multiple of 9 between 9 and 54) on the next main-thread tick,
	 * starting empty.
	 *
	 * @param viewer
	 *            the player to show the window to
	 * @param title
	 *            MiniMessage title
	 * @param size
	 *            slot count, a multiple of 9 between 9 and 54
	 * @param initial
	 *            items to place at open, {@code null} entries and trailing
	 *            shortages become air, may be {@code null}
	 * @param onClose
	 *            main-thread handler receiving the final contents snapshot; fires
	 *            exactly once
	 */
	void open(Player viewer, String title, int size, List<ItemStack> initial, Consumer<List<ItemStack>> onClose);

	/** Opens a virtual inventory with an already parsed title. */
	void open(Player viewer, Component title, int size, List<ItemStack> initial, Consumer<List<ItemStack>> onClose);

	/** Is the player currently viewing a virtual inventory from this service? */
	boolean isOpen(Player viewer);
}
