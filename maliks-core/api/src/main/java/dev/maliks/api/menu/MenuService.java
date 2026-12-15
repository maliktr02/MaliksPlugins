package dev.maliks.api.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Creates and opens chest menus.
 *
 * <p>
 * Menu clicks are cancelled by the service and dispatched to the clicked
 * {@link MenuItem}; a menu is isolated per viewer, so the same immutable
 * {@link Menu} instance can be shared by every player.
 */
public interface MenuService {

	/** Starts a builder with a MiniMessage title. */
	Menu.Builder builder(String title);

	/** Starts a builder with an already parsed title. */
	Menu.Builder builder(Component title);

	/**
	 * Opens the menu for the player on the next main-thread tick, closing any menu
	 * that was previously open.
	 */
	void open(Player viewer, Menu menu);

	/** Opens the menu, remembering {@code parent} for {@link MenuClick#back()}. */
	void open(Player viewer, Menu menu, Menu parent);

	/** Closes the currently open menu, if it belongs to this service. */
	void close(Player viewer);

	/** Is the player currently viewing a menu opened by this service? */
	boolean isOpen(Player viewer);
}
