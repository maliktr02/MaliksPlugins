package dev.maliks.kits.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

/**
 * One item entry of a kit.
 *
 * @param material
 *            item material
 * @param amount
 *            stack amount between 1 and 64
 * @param name
 *            optional MiniMessage display name; empty keeps the default name
 * @param lore
 *            optional MiniMessage lore lines
 * @param enchantments
 *            enchantment keys (for example {@code sharpness}) mapped to levels
 */
public record KitItem(Material material, int amount, String name, List<String> lore,
		Map<String, Integer> enchantments) {

	public KitItem {
		name = name == null ? "" : name;
		lore = List.copyOf(lore == null ? List.of() : lore);
		enchantments = Collections.unmodifiableMap(new LinkedHashMap<>(enchantments == null ? Map.of() : enchantments));
	}
}
