package dev.maliks.teleport.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.Warp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Builds and opens the {@code /warps} chest menu. */
public final class WarpsMenu {

	private static final int[] SLOTS_27 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
	private static final int[] SLOTS_54 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32,
			33, 34, 37, 38, 39, 40, 41, 42, 43};

	private final MaliksTeleportPlugin plugin;

	public WarpsMenu(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	public void open(Player player) {
		plugin.complete(plugin.repository().warps(), player, warps -> {
			List<Warp> visible = new ArrayList<>();
			for (Warp warp : warps) {
				if (!plugin.settings().warps().filterByPermission() || warp.isAllowed(player::hasPermission)) {
					visible.add(warp);
				}
			}
			if (visible.isEmpty()) {
				plugin.messages().send(player, "teleport.warp.none");
				return;
			}
			render(player, visible);
		});
	}

	private void render(Player player, List<Warp> warps) {
		int size = warps.size() <= 14 ? 27 : 54;
		int[] slots = size == 27 ? SLOTS_27 : SLOTS_54;
		Menu.Builder builder = plugin.menuService().builder(plugin.messages().get(player, "teleport.warp.menu-title"))
				.size(size).fill(MenuItem
						.display(HomesMenu.icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of())));
		int index = 0;
		for (Warp warp : warps) {
			if (index >= slots.length) {
				break;
			}
			builder.item(slots[index++], item(player, warp));
		}
		plugin.menuService().open(player, builder.build());
	}

	private MenuItem item(Player player, Warp warp) {
		List<Component> lore = new ArrayList<>();
		lore.add(plugin.messages().get(player, "teleport.menu.lore", Placeholder.of("world", warp.world()),
				Placeholder.of("x", format(warp.x())), Placeholder.of("y", format(warp.y())),
				Placeholder.of("z", format(warp.z()))));
		lore.add(plugin.messages().get(player, "teleport.menu.click"));
		ItemStack icon = HomesMenu.icon(Material.ENDER_PEARL,
				plugin.messages().get(player, "teleport.menu.name", Placeholder.of("name", warp.name())), lore);
		return MenuItem.of(icon, click -> {
			Player viewer = click.viewer();
			if (!warp.isAllowed(viewer::hasPermission)) {
				plugin.messages().send(viewer, "teleport.warp.denied", Placeholder.of("name", warp.name()));
				return;
			}
			Location location = plugin.location(viewer, warp.world(), warp.x(), warp.y(), warp.z(), warp.yaw(),
					warp.pitch());
			if (location != null) {
				plugin.teleport(viewer, location, "teleport.warp.teleported", Placeholder.of("name", warp.name()));
			}
		});
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}
}
