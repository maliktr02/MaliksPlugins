package dev.maliks.api.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

/**
 * Context handed to a {@link MenuItem} action. The click itself is already
 * cancelled, so the icon can never be taken out of the menu.
 */
public interface MenuClick {

	Player viewer();

	/** Slot in the top inventory that was clicked. */
	int slot();

	ClickType clickType();

	/** Opens another menu and remembers the current one as its parent. */
	void open(Menu menu);

	/** Returns to the parent menu, or closes when there is none. */
	void back();

	void close();
}
