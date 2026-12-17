package dev.maliks.shop.config;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Material;

/**
 * A shop category shown as one entry in the main menu.
 *
 * @param id
 *            lower-case category id
 * @param displayName
 *            MiniMessage name used in menus and titles
 * @param icon
 *            icon material in the category menu
 * @param items
 *            items by item id ({@code <category>.<item>}), in config order
 */
public record ShopCategory(String id, String displayName, Material icon, Map<String, ShopItem> items) {

	public ShopCategory {
		items = new LinkedHashMap<>(items);
	}

	/** All items in configuration order. */
	public Collection<ShopItem> orderedItems() {
		return items.values();
	}
}
