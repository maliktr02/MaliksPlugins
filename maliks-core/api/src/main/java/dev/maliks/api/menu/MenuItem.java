package dev.maliks.api.menu;

import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.inventory.ItemStack;

/**
 * One icon inside a {@link Menu}.
 *
 * <p>
 * The icon is cloned when stored and when read, so a menu can be reused across
 * players without one player's changes leaking into another's view.
 */
public final class MenuItem {

	private final ItemStack icon;
	private final Consumer<MenuClick> action;

	private MenuItem(ItemStack icon, Consumer<MenuClick> action) {
		Objects.requireNonNull(icon, "icon");
		this.icon = icon.clone();
		this.action = action == null ? click -> {
		} : action;
	}

	/** Icon that does something when clicked. */
	public static MenuItem of(ItemStack icon, Consumer<MenuClick> action) {
		return new MenuItem(icon, action);
	}

	/** Icon that does nothing when clicked. */
	public static MenuItem display(ItemStack icon) {
		return new MenuItem(icon, null);
	}

	public ItemStack icon() {
		return icon.clone();
	}

	public void click(MenuClick click) {
		action.accept(click);
	}
}
