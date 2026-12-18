package dev.maliks.auction.item;

import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Stores item stacks as YAML text in listing rows. Only
 * {@link YamlConfiguration} and {@link ItemStack} public API is used, so blobs
 * survive restarts on the same server version; foreign or corrupt blobs decode
 * to empty.
 */
public final class ItemSerializing {

	private ItemSerializing() {
	}

	/** Serializes an item; returns null when the stack cannot be stored. */
	public static String toBlob(ItemStack stack) {
		if (stack == null || stack.getType() == Material.AIR || stack.getAmount() <= 0) {
			return null;
		}
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("item", stack);
		return yaml.saveToString();
	}

	/** Rebuilds an item; empty for corrupt, air or unknown blobs. */
	public static Optional<ItemStack> fromBlob(String blob) {
		try {
			YamlConfiguration yaml = new YamlConfiguration();
			yaml.loadFromString(blob);
			ItemStack stack = yaml.getItemStack("item");
			if (stack == null || stack.getType() == Material.AIR || stack.getAmount() <= 0) {
				return Optional.empty();
			}
			return Optional.of(stack);
		} catch (Exception ignored) {
			return Optional.empty();
		}
	}

	/** Plain display name for messages: custom name first, then the material. */
	public static String display(ItemStack stack) {
		ItemMeta meta = stack.getItemMeta();
		if (meta != null && meta.hasDisplayName() && !meta.getDisplayName().isEmpty()) {
			return meta.getDisplayName();
		}
		return stack.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
	}
}
