package dev.maliks.shop.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 *
 * <p>
 * Invalid ids, materials and prices are skipped at load time so one typo cannot
 * take the whole shop down; every loaded item keeps the guarantees documented
 * on {@link ShopItem}.
 */
public final class ShopSettings {

	/** How per-player purchase limits roll over. */
	public enum LimitPeriod {
		/** Every day at {@code limits.reset-hour}. */
		DAILY,
		/** Every full hour. */
		HOURLY,
		/** Limits never reset on their own. */
		NONE
	}

	private final String currencySymbol;
	private final LimitPeriod limitPeriod;
	private final int resetHour;
	private final boolean dynamicEnabled;
	private final BigDecimal minMultiplier;
	private final BigDecimal maxMultiplier;
	private final long decayIntervalHours;
	private final BigDecimal decayMultiplier;
	private final String categoriesTitle;
	private final String itemsTitle;
	private final String sellTitle;
	private final Material filler;
	private final Map<String, ShopCategory> categories;
	private final Map<String, ShopItem> itemsById;

	private ShopSettings(String currencySymbol, LimitPeriod limitPeriod, int resetHour, boolean dynamicEnabled,
			BigDecimal minMultiplier, BigDecimal maxMultiplier, long decayIntervalHours, BigDecimal decayMultiplier,
			String categoriesTitle, String itemsTitle, String sellTitle, Material filler,
			Map<String, ShopCategory> categories) {
		this.currencySymbol = currencySymbol;
		this.limitPeriod = limitPeriod;
		this.resetHour = resetHour;
		this.dynamicEnabled = dynamicEnabled;
		this.minMultiplier = minMultiplier;
		this.maxMultiplier = maxMultiplier;
		this.decayIntervalHours = decayIntervalHours;
		this.decayMultiplier = decayMultiplier;
		this.categoriesTitle = categoriesTitle;
		this.itemsTitle = itemsTitle;
		this.sellTitle = sellTitle;
		this.filler = filler;
		this.categories = unmodifiableOrdered(categories);
		Map<String, ShopItem> byId = new LinkedHashMap<>();
		this.categories.values().forEach(category -> category.items().forEach(byId::put));
		this.itemsById = java.util.Collections.unmodifiableMap(byId);
	}

	/** Reads and validates the module configuration. */
	public static ShopSettings load(ConfigurationSection config) {
		String symbol = config.getString("currency.symbol", "$");
		LimitPeriod period = readPeriod(config.getString("limits.period", "daily"));
		int resetHour = clampInt(config.getInt("limits.reset-hour", 3), 0, 23);
		boolean dynamic = config.getBoolean("pricing.dynamic.enabled", true);
		BigDecimal minMultiplier = decimal(config, "pricing.dynamic.min-multiplier", new BigDecimal("0.25"));
		BigDecimal maxMultiplier = decimal(config, "pricing.dynamic.max-multiplier", new BigDecimal("4.0"));
		if (minMultiplier.signum() < 0) {
			minMultiplier = new BigDecimal("0.25");
		}
		if (maxMultiplier.compareTo(minMultiplier) < 0) {
			maxMultiplier = minMultiplier;
		}
		long decayHours = Math.max(0, config.getLong("pricing.dynamic.decay-interval-hours", 24));
		BigDecimal decayMultiplier = decimal(config, "pricing.dynamic.decay-multiplier", new BigDecimal("0.5"));
		if (decayMultiplier.signum() < 0 || decayMultiplier.compareTo(BigDecimal.ONE) > 0) {
			decayMultiplier = new BigDecimal("0.5");
		}
		String categoriesTitle = config.getString("menus.categories-title", "<dark_gray>Shop");
		String itemsTitle = config.getString("menus.items-title", "<dark_gray>Shop · <white><category></white>");
		String sellTitle = config.getString("menus.sell-title", "<dark_gray>Sell items");
		Material filler = material(config.getString("menus.filler", "BLACK_STAINED_GLASS_PANE"),
				Material.BLACK_STAINED_GLASS_PANE);

		Map<String, ShopCategory> categories = new LinkedHashMap<>();
		ConfigurationSection section = config.getConfigurationSection("categories");
		if (section != null) {
			for (String key : section.getKeys(false)) {
				ShopCategory category = readCategory(key, section.getConfigurationSection(key));
				if (category != null && !category.items().isEmpty()) {
					categories.put(category.id(), category);
				}
			}
		}
		return new ShopSettings(symbol == null ? "$" : symbol, period, resetHour, dynamic, minMultiplier, maxMultiplier,
				decayHours, decayMultiplier, categoriesTitle, itemsTitle, sellTitle, filler, categories);
	}

	/** Display-only currency prefix. */
	public String currencySymbol() {
		return currencySymbol;
	}

	/** How purchase limits roll over. */
	public LimitPeriod limitPeriod() {
		return limitPeriod;
	}

	/** Hour of day when daily limits reset. */
	public int resetHour() {
		return resetHour;
	}

	/** True when prices move with traded volume. */
	public boolean dynamicEnabled() {
		return dynamicEnabled;
	}

	/** Lowest price as a multiple of the base price. */
	public BigDecimal minMultiplier() {
		return minMultiplier;
	}

	/** Highest price as a multiple of the base price. */
	public BigDecimal maxMultiplier() {
		return maxMultiplier;
	}

	/** Hours between market decays; {@code 0} disables decaying. */
	public long decayIntervalHours() {
		return decayIntervalHours;
	}

	/** Factor applied to the net position on every decay. */
	public BigDecimal decayMultiplier() {
		return decayMultiplier;
	}

	/** MiniMessage title of the category menu. */
	public String categoriesTitle() {
		return categoriesTitle;
	}

	/** MiniMessage title of item menus; {@code <category>} is replaced. */
	public String itemsTitle() {
		return itemsTitle;
	}

	/** MiniMessage title of the sell menu. */
	public String sellTitle() {
		return sellTitle;
	}

	/** Filler icon for empty slots. */
	public Material filler() {
		return filler;
	}

	/** Categories by id, in configuration order. */
	public Map<String, ShopCategory> categories() {
		return categories;
	}

	/** Every loaded item by fully qualified id. */
	public Map<String, ShopItem> items() {
		return itemsById;
	}

	/** True when the config has nothing tradable. */
	public boolean empty() {
		return itemsById.isEmpty();
	}

	private static ShopCategory readCategory(String key, ConfigurationSection section) {
		if (section == null || !isValidId(key)) {
			return null;
		}
		String id = key.toLowerCase(Locale.ROOT);
		Material icon = material(section.getString("icon", "CHEST"), Material.CHEST);
		String display = section.getString("display-name", "");
		if (display == null || display.isBlank()) {
			display = "<white>" + capitalize(id);
		}
		Map<String, ShopItem> items = new LinkedHashMap<>();
		ConfigurationSection itemSection = section.getConfigurationSection("items");
		if (itemSection != null) {
			for (String itemKey : itemSection.getKeys(false)) {
				ShopItem item = readItem(id, itemKey, itemSection.getConfigurationSection(itemKey));
				if (item != null) {
					items.put(item.id(), item);
				}
			}
		}
		return new ShopCategory(id, display, icon, items);
	}

	private static ShopItem readItem(String categoryId, String key, ConfigurationSection section) {
		if (section == null || !isValidId(key)) {
			return null;
		}
		Material material = material(section.getString("material", null), null);
		if (material == null || material == Material.AIR || !material.isItem()) {
			return null;
		}
		String itemKey = key.toLowerCase(Locale.ROOT);
		String display = section.getString("display-name", "");
		if (display == null || display.isBlank()) {
			display = "<white>" + prettify(material);
		}
		List<String> lore = new ArrayList<>();
		for (String line : section.getStringList("lore")) {
			if (line != null && !line.isBlank()) {
				lore.add(line);
			}
		}
		BigDecimal buy = price(section, "buy-price");
		BigDecimal sell = price(section, "sell-price");
		if ((buy == null || buy.signum() <= 0) && (sell == null || sell.signum() <= 0)) {
			return null; // nothing tradable
		}
		int limit = Math.max(0, section.getInt("purchase-limit", 0));
		BigDecimal step = price(section, "dynamic-step");
		if (step == null || step.signum() < 0) {
			step = BigDecimal.ZERO;
		}
		return new ShopItem(categoryId + "." + itemKey, material, display, lore, buy, sell, limit, step);
	}

	private static LimitPeriod readPeriod(String value) {
		if (value == null) {
			return LimitPeriod.DAILY;
		}
		return switch (value.toLowerCase(Locale.ROOT)) {
			case "hourly" -> LimitPeriod.HOURLY;
			case "none" -> LimitPeriod.NONE;
			default -> LimitPeriod.DAILY;
		};
	}

	private static BigDecimal price(ConfigurationSection section, String path) {
		if (!section.isSet(path)) {
			return null;
		}
		double raw = section.getDouble(path, -1);
		if (Double.isNaN(raw) || raw < 0) {
			return null;
		}
		return BigDecimal.valueOf(raw);
	}

	private static Material material(String name, Material fallback) {
		if (name == null || name.isBlank()) {
			return fallback;
		}
		try {
			return Material.valueOf(name.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			return fallback;
		}
	}

	private static boolean isValidId(String key) {
		return key != null && key.toLowerCase(Locale.ROOT).matches("[a-z0-9_-]{1,32}");
	}

	private static String capitalize(String value) {
		return Character.toUpperCase(value.charAt(0)) + value.substring(1);
	}

	private static String prettify(Material material) {
		String[] words = material.name().toLowerCase(Locale.ROOT).split("_");
		StringBuilder builder = new StringBuilder();
		for (String word : words) {
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(capitalize(word));
		}
		return builder.toString();
	}

	private static int clampInt(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static BigDecimal decimal(ConfigurationSection section, String path, BigDecimal fallback) {
		BigDecimal value = BigDecimal.valueOf(section.getDouble(path, fallback.doubleValue()));
		return Double.isNaN(section.getDouble(path, Double.NaN)) ? fallback : value;
	}

	private static Map<String, ShopCategory> unmodifiableOrdered(Map<String, ShopCategory> categories) {
		return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(categories));
	}
}
