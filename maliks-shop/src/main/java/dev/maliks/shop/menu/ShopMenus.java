package dev.maliks.shop.menu;

import dev.maliks.api.MaliksMessages;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.shop.MaliksShopPlugin;
import dev.maliks.shop.config.ShopCategory;
import dev.maliks.shop.config.ShopItem;
import dev.maliks.shop.config.ShopSettings;
import dev.maliks.shop.pricing.DynamicPricing;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Builds the shop's chest menus.
 *
 * <p>
 * Menus are rebuilt after every trade so prices and remaining limits shown in
 * the lore always match the market. Item menus are viewer-specific because the
 * limit line depends on who is looking.
 */
public final class ShopMenus {

	private static final int ITEM_SLOTS = 45;
	private static final int BACK_SLOT = 49;

	private final MaliksShopPlugin plugin;

	public ShopMenus(MaliksShopPlugin plugin) {
		this.plugin = plugin;
	}

	/** Category overview; safe to share between viewers. */
	public Menu categories(ShopSettings settings) {
		Menu.Builder builder = Menu.builder(plugin.messages().parse(settings.categoriesTitle())).size(54)
				.fill(filler(settings));
		int slot = 0;
		for (ShopCategory category : settings.categories().values()) {
			if (slot >= ITEM_SLOTS) {
				break;
			}
			ShopCategory captured = category;
			builder.item(slot++,
					MenuItem.of(
							icon(category.icon(), plugin.messages().parse(category.displayName()),
									List.of(plugin.messages().parse("<gray>" + captured.items().size() + " items"))),
							click -> click.open(items(settings, captured, click.viewer()))));
		}
		return builder.build();
	}

	/** Buy menu for one category with per-viewer limit lines. */
	public Menu items(ShopSettings settings, ShopCategory category, Player viewer) {
		String title = settings.itemsTitle().replace("<category>", category.displayName());
		Menu.Builder builder = Menu.builder(plugin.messages().parse(title)).size(54).fill(filler(settings));
		int slot = 0;
		for (ShopItem item : category.orderedItems()) {
			if (slot >= ITEM_SLOTS) {
				break;
			}
			ShopItem captured = item;
			builder.item(slot++, MenuItem.of(itemIcon(settings, captured, viewer), click -> {
				if (click.clickType() == ClickType.SHIFT_LEFT) {
					plugin.buy(viewer, captured, 16);
				} else {
					plugin.buy(viewer, captured, 1);
				}
			}));
		}
		builder.item(BACK_SLOT, back());
		return builder.build();
	}

	/** Sell menu listing the sellable materials currently in the inventory. */
	public Menu sell(ShopSettings settings, Player viewer) {
		Menu.Builder builder = Menu.builder(plugin.messages().parse(settings.sellTitle())).size(54)
				.fill(filler(settings));
		int slot = 0;
		for (ShopItem item : settings.items().values()) {
			if (!item.sellable() || slot >= ITEM_SLOTS) {
				continue;
			}
			int count = plugin.countSellable(viewer, item);
			if (count <= 0) {
				continue;
			}
			ShopItem captured = item;
			List<Component> lines = new ArrayList<>(
					List.of(plugin.messages().parse(priceLine(settings, "Sell", unit(settings, item, false))),
							plugin.messages().parse("<gray>In inventory: <white>" + count + "</white>")));
			lines.addAll(loreLines(item.lore()));
			builder.item(slot++, MenuItem.of(icon(item.material(), plugin.messages().parse(item.displayName()), lines),
					click -> plugin.sell(viewer, captured,
							click.clickType() == ClickType.RIGHT ? 1 : plugin.countSellable(viewer, captured))));
		}
		builder.item(BACK_SLOT, back());
		return builder.build();
	}

	private ItemStack itemIcon(ShopSettings settings, ShopItem item, Player viewer) {
		List<Component> lines = new ArrayList<>();
		if (item.buyable()) {
			lines.add(plugin.messages().parse(priceLine(settings, "Buy", unit(settings, item, true))));
		}
		if (item.sellable()) {
			lines.add(plugin.messages().parse(priceLine(settings, "Sell", unit(settings, item, false))));
		}
		if (item.purchaseLimit() > 0) {
			int used = plugin.limits().used(viewer.getUniqueId(), item.id());
			lines.add(plugin.messages().parse("<gray>Limit left: <white>" + Math.max(0, item.purchaseLimit() - used)
					+ "</white>/" + item.purchaseLimit()));
		}
		lines.addAll(loreLines(item.lore()));
		if (settings.dynamicEnabled() && item.dynamicStep().signum() > 0) {
			lines.add(plugin.messages().parse("<dark_gray>Dynamic price"));
		}
		return icon(item.material(), plugin.messages().parse(item.displayName()), lines);
	}

	private String priceLine(ShopSettings settings, String label, BigDecimal price) {
		return "<gray>" + label + ": <white>" + settings.currencySymbol()
				+ price.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + "</white>";
	}

	private BigDecimal unit(ShopSettings settings, ShopItem item, boolean buySide) {
		BigDecimal base = buySide ? item.buyPrice() : item.sellPrice();
		if (!settings.dynamicEnabled() || item.dynamicStep().signum() == 0) {
			return base;
		}
		return DynamicPricing.effective(base, item.dynamicStep(), plugin.market().net(item.id()), buySide,
				settings.minMultiplier(), settings.maxMultiplier());
	}

	/**
	 * Unit price with the current market applied; shared with the buy/sell flow.
	 */
	public BigDecimal effectiveUnit(ShopSettings settings, ShopItem item, boolean buySide) {
		return unit(settings, item, buySide);
	}

	private List<Component> loreLines(List<String> configured) {
		List<Component> lines = new ArrayList<>();
		for (String line : configured) {
			lines.add(plugin.messages().parse(line));
		}
		return lines;
	}

	private MenuItem back() {
		return MenuItem.of(icon(Material.ARROW, plugin.messages().parse("<yellow>Back"), List.of()),
				click -> click.back());
	}

	private MenuItem filler(ShopSettings settings) {
		return MenuItem.display(new ItemStack(settings.filler()));
	}

	private static ItemStack icon(Material material, Component name, List<Component> lore) {
		ItemStack stack = new ItemStack(material);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(name);
			meta.lore(lore);
			stack.setItemMeta(meta);
		}
		return stack;
	}

	/**
	 * Strips MiniMessage tags so display names can be used as plain placeholders.
	 */
	public static String plain(String miniMessage) {
		return miniMessage.replaceAll("<[^>]+>", "").trim();
	}
}
