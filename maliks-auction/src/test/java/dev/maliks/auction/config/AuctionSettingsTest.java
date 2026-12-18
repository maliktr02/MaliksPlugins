package dev.maliks.auction.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalLong;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class AuctionSettingsTest {

	@Test
	void defaultsMatchShippedConfig() {
		AuctionSettings settings = AuctionSettings.load(new YamlConfiguration());

		assertThat(settings.maxDurationMinutes()).isEqualTo(10_080);
		assertThat(settings.minDurationMinutes()).isEqualTo(10);
		assertThat(settings.bidIncrement()).isEqualTo(0.10);
		assertThat(settings.taxRate()).isEqualTo(0.05);
		assertThat(settings.listingLimit()).isEqualTo(10);
		assertThat(settings.sweepSeconds()).isEqualTo(30);
		assertThat(settings.notifyOnJoin()).isTrue();
	}

	@Test
	void valuesAreClampedIntoUsableRanges() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("max-duration-minutes", 999_999);
		config.set("min-duration-minutes", 50_000);
		config.set("bid-increment", 5.0);
		config.set("tax-rate", -1.0);
		config.set("listing-limit", 5_000);
		config.set("sweep-seconds", 1);

		AuctionSettings settings = AuctionSettings.load(config);

		assertThat(settings.maxDurationMinutes()).isEqualTo(10_080);
		assertThat(settings.minDurationMinutes()).isEqualTo(10_080);
		assertThat(settings.bidIncrement()).isEqualTo(0.50);
		assertThat(settings.taxRate()).isZero();
		assertThat(settings.listingLimit()).isEqualTo(100);
		assertThat(settings.sweepSeconds()).isEqualTo(5);
	}

	@Test
	void durationsParseWithUnitSuffixes() {
		assertThat(AuctionSettings.parseDuration("30m").orElse(-1)).isEqualTo(30);
		assertThat(AuctionSettings.parseDuration("2h").orElse(-1)).isEqualTo(120);
		assertThat(AuctionSettings.parseDuration("3d").orElse(-1)).isEqualTo(4_320);
		assertThat(AuctionSettings.parseDuration("45").orElse(-1)).isEqualTo(45);
		assertThat(AuctionSettings.parseDuration("0h").isPresent()).isFalse();
		assertThat(AuctionSettings.parseDuration("soon").isPresent()).isFalse();
	}

	@Test
	void clampDurationFitsTheConfiguredWindow() {
		AuctionSettings settings = AuctionSettings.load(new YamlConfiguration());

		assertThat(settings.clampDuration(1)).isEqualTo(10);
		assertThat(settings.clampDuration(60)).isEqualTo(60);
		assertThat(settings.clampDuration(999_999)).isEqualTo(10_080);
	}
}
