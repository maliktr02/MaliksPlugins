package dev.maliks.kits.config;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;

/**
 * One configured kit.
 *
 * @param id
 *            lowercase kit id
 * @param displayName
 *            MiniMessage name shown in menus and messages
 * @param icon
 *            material used in the kit menu
 * @param items
 *            items handed out on claim
 * @param cooldownSeconds
 *            base cooldown in seconds; 0 disables the cooldown
 * @param permission
 *            extra permission node; empty means no extra permission
 * @param oneTime
 *            when true the kit is recorded in Core's claim ledger instead of
 *            using the cooldown table
 * @param commands
 *            console commands run on claim
 * @param messages
 *            MiniMessage lines sent on claim
 */
public record KitDefinition(String id, String displayName, Material icon, List<KitItem> items, long cooldownSeconds,
		String permission, boolean oneTime, List<String> commands, List<String> messages) {

	public KitDefinition {
		displayName = displayName == null || displayName.isBlank() ? id : displayName;
		icon = icon == null ? Material.CHEST : icon;
		items = List.copyOf(items == null ? List.of() : items);
		permission = permission == null ? "" : permission.trim();
		commands = List.copyOf(commands == null ? List.of() : commands);
		messages = List.copyOf(messages == null ? List.of() : messages);
		cooldownSeconds = Math.max(0L, cooldownSeconds);
	}

	/**
	 * Material names shown as a readable preview entry, e.g. {@code Stone Sword}.
	 */
	public static String readableMaterial(Material material) {
		String raw = material == null ? "" : material.name().toLowerCase(java.util.Locale.ROOT);
		String[] words = raw.split("_");
		StringBuilder builder = new StringBuilder();
		for (String word : words) {
			if (word.isEmpty()) {
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return builder.toString();
	}

	/**
	 * Enchantment keys merged across the kit items, for documentation and tests.
	 */
	public static Map<String, Integer> maxEnchantments(List<KitItem> items) {
		Map<String, Integer> result = new java.util.LinkedHashMap<>();
		for (KitItem item : items) {
			for (Map.Entry<String, Integer> entry : item.enchantments().entrySet()) {
				result.merge(entry.getKey(), entry.getValue(), Math::max);
			}
		}
		return result;
	}
}
