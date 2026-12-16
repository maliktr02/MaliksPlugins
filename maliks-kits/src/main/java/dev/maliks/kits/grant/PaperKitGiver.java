package dev.maliks.kits.grant;

import dev.maliks.kits.MaliksKitsPlugin;
import dev.maliks.kits.config.KitDefinition;
import dev.maliks.kits.config.KitItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Grants a kit on the main thread: items, console commands and messages. */
public final class PaperKitGiver implements KitGiver {

	private final MaliksKitsPlugin plugin;

	public PaperKitGiver(MaliksKitsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public void give(UUID playerId, KitDefinition kit) {
		plugin.scheduler().runSync(() -> apply(playerId, kit));
	}

	private void apply(UUID playerId, KitDefinition kit) {
		Player online = Bukkit.getPlayer(playerId);
		String name = online != null ? online.getName() : Bukkit.getOfflinePlayer(playerId).getName();
		if (name == null) {
			name = playerId.toString();
		}
		if (online == null) {
			plugin.getLogger()
					.warning("Kit '" + kit.id() + "' was claimed by offline player " + name + " (items skipped).");
		} else {
			for (KitItem item : kit.items()) {
				ItemStack stack = buildItem(item);
				for (ItemStack leftover : online.getInventory().addItem(stack).values()) {
					online.getWorld().dropItemNaturally(online.getLocation(), leftover);
				}
			}
			for (String message : kit.messages()) {
				online.sendMessage(plugin.messages().parse(render(message, name, playerId, kit.id())));
			}
		}
		for (String command : kit.commands()) {
			String rendered = render(command, name, playerId, kit.id());
			if (!rendered.isBlank()) {
				Bukkit.dispatchCommand(Bukkit.getConsoleSender(), rendered);
			}
		}
	}

	private ItemStack buildItem(KitItem item) {
		ItemStack stack = new ItemStack(item.material(), item.amount());
		ItemMeta meta = stack.getItemMeta();
		if (meta == null) {
			return stack;
		}
		if (!item.name().isBlank()) {
			meta.displayName(plugin.messages().parse(item.name()));
		}
		if (!item.lore().isEmpty()) {
			List<Component> lore = item.lore().stream().map(line -> plugin.messages().parse(line)).toList();
			meta.lore(lore);
		}
		for (Map.Entry<String, Integer> entry : item.enchantments().entrySet()) {
			Enchantment enchantment = resolveEnchantment(entry.getKey());
			if (enchantment == null) {
				plugin.getLogger().warning(
						"Unknown enchantment '" + entry.getKey() + "' in kit '" + item.material() + "' item; skipped.");
				continue;
			}
			meta.addEnchant(enchantment, entry.getValue(), true);
		}
		stack.setItemMeta(meta);
		return stack;
	}

	private static Enchantment resolveEnchantment(String key) {
		try {
			NamespacedKey namespaced = key.contains(":") ? NamespacedKey.fromString(key) : NamespacedKey.minecraft(key);
			return namespaced == null ? null : Enchantment.getByKey(namespaced);
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private static String render(String template, String playerName, UUID playerId, String kitId) {
		Map<String, String> values = new HashMap<>();
		values.put("player", playerName);
		values.put("uuid", playerId.toString());
		values.put("kit", kitId);
		String result = template;
		for (Map.Entry<String, String> entry : values.entrySet()) {
			result = result.replace("<" + entry.getKey() + ">", entry.getValue());
		}
		return result;
	}
}
