package dev.maliks.backpack.config;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}; every backpack is clamped to a usable
 * shape so a typo degrades the module instead of breaking it. There is always
 * at least a {@code default} backpack, even when the section is missing.
 */
public final class BackpackSettings {

	private static final int MIN_ROWS = 1;
	private static final int MAX_ROWS = 6;

	/** One configured backpack. */
	public record Backpack(String id, String display, int rows, String permission) {

		/** Slot count of the window. */
		public int slots() {
			return rows * 9;
		}

		/** True when opening this backpack needs an extra permission. */
		public boolean locked() {
			return permission != null && !permission.isEmpty();
		}
	}

	private final Map<String, Backpack> backpacks;

	private BackpackSettings(Map<String, Backpack> backpacks) {
		this.backpacks = backpacks;
	}

	/** Reads, validates and clamps the module configuration. */
	public static BackpackSettings load(ConfigurationSection config) {
		Map<String, Backpack> parsed = new LinkedHashMap<>();
		ConfigurationSection section = config.getConfigurationSection("backpacks");
		if (section != null) {
			for (String rawId : section.getKeys(false)) {
				ConfigurationSection entry = section.getConfigurationSection(rawId);
				if (entry == null) {
					continue;
				}
				String id = rawId.toLowerCase(Locale.ROOT);
				String display = entry.getString("display", "<dark_green>" + rawId + "</dark_green>");
				int rows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, entry.getInt("rows", 6)));
				String permission = entry.getString("permission", "").trim();
				parsed.put(id, new Backpack(id, display, rows, permission.isEmpty() ? null : permission));
			}
		}
		if (parsed.isEmpty()) {
			parsed.put("default", new Backpack("default", "<dark_green>Backpack</dark_green>", 6, null));
		}
		return new BackpackSettings(parsed);
	}

	/** Looks a backpack up by id, case-insensitively. */
	public Optional<Backpack> find(String id) {
		return id == null ? Optional.empty() : Optional.ofNullable(backpacks.get(id.toLowerCase(Locale.ROOT)));
	}

	/** Every configured backpack, in config order. */
	public Collection<Backpack> all() {
		return backpacks.values();
	}
}
