package dev.maliks.auction.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.auction.MaliksAuctionPlugin;
import dev.maliks.auction.item.ItemSerializing;
import dev.maliks.auction.storage.AuctionRepository;
import dev.maliks.auction.storage.AuctionRepository.Row;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Builds the auction house chest menus.
 *
 * <p>
 * Browse pages show the real listed items; the confirm menu turns a listing
 * into exactly one action for the viewer: buy, bid, or cancel your own.
 */
public final class AuctionMenus {

	private static final int MENU_SIZE = 54;
	private static final int ITEM_SLOTS = 45;
	private static final int ACTION_SLOT = 30;
	private static final int REMOVE_SLOT = 32;
	private static final int BACK_SLOT = 49;
	private static final int PREV_SLOT = 45;
	private static final int NEXT_SLOT = 53;

	private final MaliksAuctionPlugin plugin;

	public AuctionMenus(MaliksAuctionPlugin plugin) {
		this.plugin = plugin;
	}

	/** Opens one page of active listings. */
	public void openBrowse(Player viewer, int page, List<Row> rows) {
		Menu.Builder builder = Menu.builder(plugin.messages().get(viewer, "ah.browse-title")).size(MENU_SIZE)
				.fill(filler());
		int slot = 0;
		for (Row row : rows) {
			if (slot >= ITEM_SLOTS) {
				break;
			}
			int itemSlot = slot++;
			builder.item(itemSlot, MenuItem.of(displayItem(row, browseLore(viewer, row)),
					click -> plugin.openConfirm(viewer, row.id())));
		}
		if (page > 1) {
			builder.item(PREV_SLOT, MenuItem.of(navItem("«"), click -> plugin.openBrowse(viewer, page - 1)));
		}
		if (rows.size() >= ITEM_SLOTS) {
			builder.item(NEXT_SLOT, MenuItem.of(navItem("»"), click -> plugin.openBrowse(viewer, page + 1)));
		}
		plugin.menuService().open(viewer, builder.build());
	}

	/** One listing with the single action available to the viewer. */
	public void openConfirm(Player viewer, Row row) {
		Menu.Builder builder = Menu
				.builder(plugin.messages().get(viewer, "ah.confirm-title", Placeholder.of("id", row.id())))
				.size(MENU_SIZE).fill(filler());
		builder.item(22, MenuItem.display(displayItem(row, confirmLore(viewer, row))));

		boolean mine = row.seller().equals(viewer.getUniqueId());
		boolean active = AuctionRepository.ACTIVE.equals(row.status());
		if (mine && active) {
			builder.item(ACTION_SLOT,
					MenuItem.of(button(Material.BARRIER, plugin.messages().get(viewer, "ah.cancel-button")), click -> {
						click.close();
						plugin.cancel(viewer, row);
					}));
		} else if (!mine && active && AuctionRepository.MODE_BIN.equals(row.mode())) {
			BigDecimal price = BigDecimal.valueOf(row.priceCents(), 2);
			builder.item(ACTION_SLOT, MenuItem.of(button(Material.EMERALD,
					plugin.messages().get(viewer, "ah.buy-button", Placeholder.of("money", plugin.format(price)))),
					click -> {
						click.close();
						plugin.buy(viewer, row);
					}));
		} else if (!mine && active && AuctionRepository.MODE_AUCTION.equals(row.mode())) {
			BigDecimal next = BigDecimal.valueOf(plugin.engine().nextBid(row), 2);
			builder.item(ACTION_SLOT, MenuItem.of(button(Material.GOLD_INGOT,
					plugin.messages().get(viewer, "ah.bid-button", Placeholder.of("money", plugin.format(next)))),
					click -> {
						click.close();
						plugin.bid(viewer, row);
					}));
		}
		if (!mine && active && viewer.hasPermission("maliks.auction.admin")) {
			builder.item(REMOVE_SLOT,
					MenuItem.of(button(Material.BARRIER, plugin.messages().get(viewer, "ah.remove-button")), click -> {
						click.close();
						plugin.adminRemove(viewer, row);
					}));
		}
		builder.item(BACK_SLOT, MenuItem.of(navItem("«"), click -> plugin.openBrowse(viewer, 1)));
		plugin.menuService().open(viewer, builder.build());
	}

	// ------------------------------------------------------------------ lore

	private List<Component> browseLore(Player viewer, Row row) {
		List<Component> lore = new ArrayList<>();
		lore.add(plugin.messages().get(viewer, "ah.lore-seller",
				Placeholder.of("seller", plugin.displayName(row.seller()))));
		lore.add(listingLine(viewer, row));
		if (!AuctionRepository.ACTIVE.equals(row.status())) {
			lore.add(plugin.messages().get(viewer, "ah.lore-status", Placeholder.of("status", row.status())));
		}
		return lore;
	}

	private List<Component> confirmLore(Player viewer, Row row) {
		List<Component> lore = new ArrayList<>();
		lore.add(plugin.messages().get(viewer, "ah.lore-seller",
				Placeholder.of("seller", plugin.displayName(row.seller()))));
		lore.add(listingLine(viewer, row));
		lore.add(plugin.messages().get(viewer, "ah.lore-status", Placeholder.of("status", row.status())));
		return lore;
	}

	private Component listingLine(Player viewer, Row row) {
		if (AuctionRepository.MODE_BIN.equals(row.mode())) {
			return plugin.messages().get(viewer, "ah.lore-bin",
					Placeholder.of("money", plugin.format(BigDecimal.valueOf(row.priceCents(), 2))));
		}
		String time = remaining(row.expiresAt());
		if (row.bidCents() > 0) {
			return plugin.messages().get(viewer, "ah.lore-auction",
					Placeholder.of("money", plugin.format(BigDecimal.valueOf(row.bidCents(), 2))),
					Placeholder.of("time", time));
		}
		return plugin.messages().get(viewer, "ah.lore-nobid",
				Placeholder.of("money", plugin.format(BigDecimal.valueOf(row.priceCents(), 2))),
				Placeholder.of("time", time));
	}

	// ----------------------------------------------------------------- items

	private ItemStack displayItem(Row row, List<Component> lore) {
		ItemStack base = ItemSerializing.fromBlob(row.item()).orElseGet(() -> new ItemStack(Material.CHEST));
		ItemStack stack = base.clone();
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.lore(lore);
			stack.setItemMeta(meta);
		}
		return stack;
	}

	private ItemStack navItem(String label) {
		ItemStack stack = new ItemStack(Material.ARROW);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(Component.text(label));
			stack.setItemMeta(meta);
		}
		return stack;
	}

	private ItemStack button(Material material, Component name) {
		ItemStack stack = new ItemStack(material);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(name);
			stack.setItemMeta(meta);
		}
		return stack;
	}

	private MenuItem filler() {
		ItemStack stack = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(Component.empty());
			stack.setItemMeta(meta);
		}
		return MenuItem.display(stack);
	}

	// ------------------------------------------------------------------ time

	/** Coarse "3d 4h" style countdown for lore lines. */
	public static String remaining(Long expiresAt) {
		if (expiresAt == null) {
			return "";
		}
		long minutes = Math.max(0, (expiresAt - System.currentTimeMillis()) / 60_000L);
		long days = minutes / 1_440;
		long hours = (minutes % 1_440) / 60;
		long mins = minutes % 60;
		StringBuilder text = new StringBuilder();
		if (days > 0) {
			text.append(days).append("d ");
		}
		if (days > 0 || hours > 0) {
			text.append(hours).append("h ");
		}
		text.append(mins).append("m");
		return text.toString();
	}
}
