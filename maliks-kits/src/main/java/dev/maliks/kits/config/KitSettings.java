package dev.maliks.kits.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/** Type-safe view over {@code config.yml}. */
public record KitSettings(long defaultCooldownSeconds, Map<String, Double> cooldownTiers,
		Map<String, KitDefinition> kits) {

	public KitSettings {
		cooldownTiers = Collections.unmodifiableMap(new LinkedHashMap<>(cooldownTiers));
		kits = Collections.unmodifiableMap(new LinkedHashMap<>(kits));
	}

	public static KitSettings load(FileConfiguration config) {
		long defaultCooldown = Math.max(0L, config.getLong("default-cooldown-seconds", 3600L));
		Map<String, Double> tiers = parseTiers(config.getConfigurationSection("cooldowns.tiers"));
		Map<String, KitDefinition> kits = parseKits(config.getConfigurationSection("kits"), defaultCooldown);
		return new KitSettings(defaultCooldown, tiers, kits);
	}

	public KitDefinition kit(String id) {
		return id == null ? null : kits.get(id.trim().toLowerCase(Locale.ROOT));
	}

	public static boolean isValidKitId(String id) {
		if (id == null || id.isEmpty() || id.length() > 32) {
			return false;
		}
		for (int index = 0; index < id.length(); index++) {
			char character = id.charAt(index);
			boolean allowed = (character >= 'a' && character <= 'z') || (character >= '0' && character <= '9')
					|| character == '_' || character == '-';
			if (!allowed) {
				return false;
			}
		}
		return true;
	}

	private static Map<String, Double> parseTiers(ConfigurationSection section) {
		Map<String, Double> tiers = new LinkedHashMap<>();
		if (section == null) {
			return tiers;
		}
		for (String rawKey : section.getKeys(false)) {
			String key = rawKey.trim().toLowerCase(Locale.ROOT);
			if (!isValidKitId(key)) {
				continue;
			}
			double value = section.getDouble(rawKey, 1.0);
			if (Double.isNaN(value)) {
				continue;
			}
			tiers.put(key, Math.max(0.0, Math.min(1.0, value)));
		}
		return tiers;
	}

	private static Map<String, KitDefinition> parseKits(ConfigurationSection section, long defaultCooldown) {
		Map<String, KitDefinition> kits = new LinkedHashMap<>();
		if (section == null) {
			return kits;
		}
		for (String rawKey : section.getKeys(false)) {
			ConfigurationSection entry = section.getConfigurationSection(rawKey);
			if (entry == null) {
				continue;
			}
			String id = rawKey.trim().toLowerCase(Locale.ROOT);
			if (!isValidKitId(id)) {
				continue;
			}
			Material icon = Material.matchMaterial(entry.getString("icon", "CHEST"));
			long cooldown = entry.contains("cooldown-seconds")
					? Math.max(0L, entry.getLong("cooldown-seconds", defaultCooldown))
					: defaultCooldown;
			kits.put(id,
					new KitDefinition(id, entry.getString("display-name", id), icon, parseItems(entry.getList("items")),
							cooldown, entry.getString("permission", ""), entry.getBoolean("one-time", false),
							strings(entry.getList("commands")), strings(entry.getList("messages"))));
		}
		return kits;
	}

	private static List<KitItem> parseItems(List<?> rawItems) {
		List<KitItem> items = new ArrayList<>();
		if (rawItems == null) {
			return items;
		}
		for (Object raw : rawItems) {
			if (!(raw instanceof Map<?, ?> map)) {
				continue;
			}
			Object rawMaterial = map.get("material");
			Material material = Material.matchMaterial(rawMaterial == null ? "" : rawMaterial.toString().trim());
			if (material == null || material == Material.AIR) {
				continue;
			}
			int amount = 1;
			Object rawAmount = map.get("amount");
			if (rawAmount instanceof Number number) {
				amount = number.intValue();
			} else if (rawAmount != null) {
				try {
					amount = Integer.parseInt(rawAmount.toString().trim());
				} catch (NumberFormatException ignored) {
					amount = 1;
				}
			}
			amount = Math.max(1, Math.min(64, amount));
			Map<String, Integer> enchantments = new LinkedHashMap<>();
			if (map.get("enchantments") instanceof Map<?, ?> enchantMap) {
				for (Map.Entry<?, ?> enchant : enchantMap.entrySet()) {
					if (enchant.getKey() == null) {
						continue;
					}
					String key = enchant.getKey().toString().trim().toLowerCase(Locale.ROOT);
					if (key.isEmpty()) {
						continue;
					}
					int level = 1;
					if (enchant.getValue() instanceof Number number) {
						level = number.intValue();
					} else if (enchant.getValue() != null) {
						try {
							level = Integer.parseInt(enchant.getValue().toString().trim());
						} catch (NumberFormatException ignored) {
							level = 1;
						}
					}
					enchantments.put(key, Math.max(1, Math.min(255, level)));
				}
			}
			items.add(new KitItem(material, amount, strings(map.get("name")).stream().findFirst().orElse(""),
					strings(map.get("lore")), enchantments));
		}
		return items;
	}

	private static List<String> strings(Object raw) {
		if (raw instanceof List<?> list) {
			List<String> values = new ArrayList<>();
			for (Object element : list) {
				if (element != null) {
					values.add(element.toString());
				}
			}
			return values;
		}
		if (raw != null) {
			return List.of(raw.toString());
		}
		return List.of();
	}
}
