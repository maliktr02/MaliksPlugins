package dev.maliks.shop.limits;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.shop.config.ShopSettings;
import java.time.LocalDateTime;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class PurchaseLimitsTest {

	private static ShopSettings settings(String period, int resetHour) {
		YamlConfiguration config = new YamlConfiguration();
		config.set("limits.period", period);
		config.set("limits.reset-hour", resetHour);
		return ShopSettings.load(config);
	}

	@Test
	void hourlyKeysSwitchEveryHour() {
		ShopSettings settings = settings("hourly", 0);

		assertThat(PurchaseLimits.periodKey(settings, LocalDateTime.of(2026, 12, 17, 14, 0))).isEqualTo("h2026121714");
		assertThat(PurchaseLimits.periodKey(settings, LocalDateTime.of(2026, 12, 17, 15, 0))).isEqualTo("h2026121715");
	}

	@Test
	void dailyKeysRollOverAtTheResetHour() {
		ShopSettings settings = settings("daily", 3);

		// 02:59 still belongs to the previous day; 03:00 starts a new period.
		assertThat(PurchaseLimits.periodKey(settings, LocalDateTime.of(2026, 12, 17, 2, 59))).isEqualTo("d20261216");
		assertThat(PurchaseLimits.periodKey(settings, LocalDateTime.of(2026, 12, 17, 3, 0))).isEqualTo("d20261217");
	}

	@Test
	void noResetUsesOneFixedKey() {
		ShopSettings settings = settings("none", 0);

		assertThat(PurchaseLimits.periodKey(settings, LocalDateTime.of(2026, 12, 17, 3, 0)))
				.isEqualTo(PurchaseLimits.periodKey(settings, LocalDateTime.of(2030, 1, 1, 0, 0))).isEqualTo("all");
	}
}
