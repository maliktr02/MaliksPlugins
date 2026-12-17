package dev.maliks.shop.config;

import java.math.BigDecimal;
import org.bukkit.Material;

/**
 * One tradable item.
 *
 * @param id
 *            fully qualified {@code <category>.<item>} id
 * @param material
 *            traded material
 * @param displayName
 *            MiniMessage display name, never blank
 * @param lore
 *            extra MiniMessage lore lines under the price lines
 * @param buyPrice
 *            money per unit, or {@code null} when not buyable
 * @param sellPrice
 *            money per unit, or {@code null} when not sellable
 * @param purchaseLimit
 *            units per player per limit period, {@code 0} = unlimited
 * @param dynamicStep
 *            price movement per net traded unit, {@code 0} = static
 */
public record ShopItem(String id, Material material, String displayName, java.util.List<String> lore,
		BigDecimal buyPrice, BigDecimal sellPrice, int purchaseLimit, BigDecimal dynamicStep) {

	public ShopItem {
		lore = java.util.List.copyOf(lore);
	}

	/** True when the item has a usable buy price. */
	public boolean buyable() {
		return buyPrice != null && buyPrice.signum() > 0;
	}

	/** True when the item has a usable sell price. */
	public boolean sellable() {
		return sellPrice != null && sellPrice.signum() > 0;
	}
}
