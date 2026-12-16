package dev.maliks.teleport.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.api.Home;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Builds and opens the {@code /homes} chest menu. */
public final class HomesMenu {

	private static final int[] SLOTS_27 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
	private static final int[] SLOTS_54 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32,
			33, 34, 37, 38, 39, 40, 41, 42, 43};

	private final MaliksTeleportPlugin plugin;

	public HomesMenu(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	public void open(Player player) {
		plugin.complete(plugin.repository().homes(player.getUniqueId()), player, homes -> {
			if (homes.isEmpty()) {
				plugin.messages().send(player, "teleport.home.none");
				return;
			}
			render(player, homes);
		});
	}

	private void render(Player player, List<Home> homes) {
		int size = homes.size() <= 14 ? 27 : 54;
		int[] slots = size == 27 ? SLOTS_27 : SLOTS_54;
		Menu.Builder builder = plugin.menuService().builder(plugin.messages().get(player, "teleport.home.menu-title"))
				.size(size)
				.fill(MenuItem.display(icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of())));
		int index = 0;
		for (Home home : homes) {
			if (index >= slots.length) {
				break;
			}
			builder.item(slots[index++], item(player, home));
		}
		plugin.menuService().open(player, builder.build());
	}

	private MenuItem item(Player player, Home home) {
		List<Component> lore = new ArrayList<>();
		lore.add(plugin.messages().get(player, "teleport.menu.lore", Placeholder.of("world", home.world()),
				Placeholder.of("x", format(home.x())), Placeholder.of("y", format(home.y())),
				Placeholder.of("z", format(home.z()))));
		lore.add(plugin.messages().get(player, "teleport.menu.click"));
		ItemStack icon = icon(Material.RED_BED,
				plugin.messages().get(player, "teleport.menu.name", Placeholder.of("name", home.name())), lore);
		return MenuItem.of(icon, click -> {
			Player viewer = click.viewer();
			Location location = plugin.location(viewer, home.world(), home.x(), home.y(), home.z(), home.yaw(),
					home.pitch());
			if (location != null) {
				plugin.teleport(viewer, location, "teleport.home.teleported", Placeholder.of("name", home.name()));
			}
		});
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	static ItemStack icon(Material material, Component name, List<Component> lore) {
		ItemStack stack = new ItemStack(material);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(name);
			if (lore != null && !lore.isEmpty()) {
				meta.lore(lore);
			}
			stack.setItemMeta(meta);
		}
		return stack;
	}
}
