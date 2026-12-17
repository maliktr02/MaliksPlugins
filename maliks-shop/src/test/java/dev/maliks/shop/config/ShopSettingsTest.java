package dev.maliks.shop.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ShopSettingsTest {

	@Test
	void emptyConfigYieldsAnEmptyShopWithSafeDefaults() {
		ShopSettings settings = ShopSettings.load(new YamlConfiguration());

		assertThat(settings.empty()).isTrue();
		assertThat(settings.currencySymbol()).isEqualTo("$");
		assertThat(settings.limitPeriod()).isEqualTo(ShopSettings.LimitPeriod.DAILY);
		assertThat(settings.resetHour()).isEqualTo(3);
		assertThat(settings.dynamicEnabled()).isTrue();
		assertThat(settings.decayIntervalHours()).isEqualTo(24);
		assertThat(settings.minMultiplier()).isEqualByComparingTo("0.25");
		assertThat(settings.maxMultiplier()).isEqualByComparingTo("4.0");
	}

	@Test
	void parsesCategoriesAndQualifiedItemIds() {
		YamlConfiguration config = sample();

		ShopSettings settings = ShopSettings.load(config);

		assertThat(settings.categories().keySet()).containsExactly("blocks", "farming");
		ShopItem stone = settings.items().get("blocks.stone");
		assertThat(stone.material()).isEqualTo(Material.STONE);
		assertThat(stone.buyPrice()).isEqualByComparingTo("1.0");
		assertThat(stone.sellPrice()).isEqualByComparingTo("0.5");
		assertThat(stone.purchaseLimit()).isEqualTo(2000);
		assertThat(stone.dynamicStep()).isEqualByComparingTo("0.0005");
		assertThat(stone.displayName()).contains("Stone");
	}

	@Test
	void skipsBrokenEntriesButKeepsTheRest() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("categories.blocks.items.good.material", "STONE");
		config.set("categories.blocks.items.good.buy-price", 2);
		config.set("categories.blocks.items.nomaterial.sell-price", 1);
		config.set("categories.blocks.items.badmaterial.material", "NOT_A_MATERIAL");
		config.set("categories.blocks.items.untradable.material", "DIRT");
		config.set("categories.blocks.items.untradable.buy-price", -5);
		config.set("categories.bad id.items.x.material", "STONE");
		config.set("categories.bad id.items.x.buy-price", 1);
		config.set("categories.empty.icon", "CHEST");

		ShopSettings settings = ShopSettings.load(config);

		assertThat(settings.categories().keySet()).containsExactly("blocks");
		assertThat(settings.items().keySet()).containsExactly("blocks.good");
	}

	@Test
	void missingTradabilityDefaultsToDisplayAndZeroStep() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("categories.tools.items.pickaxe.material", "STONE_PICKAXE");
		config.set("categories.tools.items.pickaxe.sell-price", 3);

		ShopItem item = ShopSettings.load(config).items().get("tools.pickaxe");

		assertThat(item.buyable()).isFalse();
		assertThat(item.sellable()).isTrue();
		assertThat(item.purchaseLimit()).isZero();
		assertThat(item.dynamicStep()).isEqualByComparingTo(BigDecimal.ZERO);
	}

	@Test
	void periodAndDecayAreClamped() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("limits.period", "hOuRlY");
		config.set("limits.reset-hour", 99);
		config.set("pricing.dynamic.decay-interval-hours", -5);
		config.set("pricing.dynamic.decay-multiplier", 9);

		ShopSettings settings = ShopSettings.load(config);

		assertThat(settings.limitPeriod()).isEqualTo(ShopSettings.LimitPeriod.HOURLY);
		assertThat(settings.resetHour()).isEqualTo(23);
		assertThat(settings.decayIntervalHours()).isZero();
		assertThat(settings.decayMultiplier()).isEqualByComparingTo("0.5");
	}

	private static YamlConfiguration sample() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("categories.blocks.display-name", "<green>Blocks");
		config.set("categories.blocks.icon", "GRASS_BLOCK");
		config.set("categories.blocks.items.stone.material", "STONE");
		config.set("categories.blocks.items.stone.buy-price", 1.0);
		config.set("categories.blocks.items.stone.sell-price", 0.5);
		config.set("categories.blocks.items.stone.purchase-limit", 2000);
		config.set("categories.blocks.items.stone.dynamic-step", 0.0005);
		config.set("categories.farming.items.wheat.material", "WHEAT");
		config.set("categories.farming.items.wheat.buy-price", 2.0);
		return config;
	}
}
