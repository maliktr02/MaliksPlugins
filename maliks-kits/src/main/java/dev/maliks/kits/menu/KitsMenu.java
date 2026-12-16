package dev.maliks.kits.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.kits.MaliksKitsPlugin;
import dev.maliks.kits.api.KitStatus;
import dev.maliks.kits.config.KitDefinition;
import dev.maliks.kits.config.KitItem;
import dev.maliks.kits.util.Durations;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Builds and opens the {@code /kits} preview menu. */
public final class KitsMenu {

	private static final int[] SLOTS_27 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
	private static final int[] SLOTS_54 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32,
			33, 34, 37, 38, 39, 40, 41, 42, 43};

	private final MaliksKitsPlugin plugin;

	public KitsMenu(MaliksKitsPlugin plugin) {
		this.plugin = plugin;
	}

	public void open(Player player) {
		if (plugin.settings().kits().isEmpty()) {
			plugin.messages().send(player, "kits.list-empty");
			return;
		}
		plugin.complete(plugin.kitService().statuses(player.getUniqueId()), player,
				statuses -> render(player, statuses));
	}

	private void render(Player player, Map<String, KitStatus> statuses) {
		List<KitDefinition> kits = new ArrayList<>(plugin.settings().kits().values());
		int size = kits.size() <= SLOTS_27.length ? 27 : 54;
		int[] slots = size == 27 ? SLOTS_27 : SLOTS_54;
		Menu.Builder builder = plugin.menuService().builder(plugin.messages().get(player, "kits.menu.title")).size(size)
				.fill(MenuItem.display(icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of())));
		for (int index = 0; index < kits.size() && index < slots.length; index++) {
			KitDefinition kit = kits.get(index);
			KitStatus status = statuses.getOrDefault(kit.id(), new KitStatus(kit.id(), kit.oneTime(), false, 0L));
			builder.item(slots[index], item(player, kit, status));
		}
		plugin.menuService().open(player, builder.build());
	}

	private MenuItem item(Player player, KitDefinition kit, KitStatus status) {
		boolean locked = !plugin.kitService().canUse(player.getUniqueId(), kit);
		List<Component> lore = new ArrayList<>();
		if (locked) {
			lore.add(plugin.messages().get(player, "kits.menu.status-locked"));
		} else if (status.claimed()) {
			lore.add(plugin.messages().get(player, "kits.menu.status-claimed"));
		} else if (status.remainingMillis() > 0L) {
			lore.add(plugin.messages().get(player, "kits.menu.status-cooldown",
					Placeholder.of("time", Durations.format(status.remainingMillis()))));
		} else {
			lore.add(plugin.messages().get(player, "kits.menu.status-ready"));
		}
		if (kit.oneTime()) {
			lore.add(plugin.messages().get(player, "kits.menu.one-time"));
		} else if (kit.cooldownSeconds() > 0L) {
			long cooldownMillis = plugin.kitService().effectiveCooldownMillis(player.getUniqueId(), kit);
			lore.add(plugin.messages().get(player, "kits.menu.cooldown",
					Placeholder.of("time", cooldownMillis <= 0L ? "0s" : Durations.format(cooldownMillis))));
		}
		if (!kit.items().isEmpty()) {
			lore.add(plugin.messages().get(player, "kits.menu.preview-header"));
			for (KitItem item : kit.items()) {
				lore.add(
						plugin.messages().get(player, "kits.menu.preview-item", Placeholder.of("amount", item.amount()),
								Placeholder.of("item", KitDefinition.readableMaterial(item.material()))));
			}
		}
		ItemStack icon = icon(kit.icon(), plugin.messages().parse(kit.displayName()), lore);
		return MenuItem.of(icon, click -> {
			Player viewer = click.viewer();
			plugin.complete(plugin.kitService().claim(viewer.getUniqueId(), kit.id()), viewer, result -> {
				plugin.announceClaim(viewer, result);
				open(viewer);
			});
		});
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
