package dev.maliks.afk.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class AfkSettingsTest {

	@Test
	void defaultsAreSane() {
		AfkSettings settings = AfkSettings.load(new YamlConfiguration());

		assertThat(settings.timeoutMillis()).isEqualTo(300_000);
		assertThat(settings.checkIntervalTicks()).isEqualTo(20);
		assertThat(settings.moveThresholdSquared()).isEqualTo(1.0);
		assertThat(settings.broadcast()).isTrue();
		assertThat(settings.soundEnabled()).isTrue();
		assertThat(settings.sound()).isEqualTo("entity.enderman.teleport");
	}

	@Test
	void valuesAreClamped() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("timeout-seconds", 1);
		config.set("check-interval-ticks", 100000);
		config.set("move-threshold-blocks", 0);
		config.set("announcements.volume", 4);
		config.set("announcements.pitch", -1);

		AfkSettings settings = AfkSettings.load(config);

		assertThat(settings.timeoutMillis()).isEqualTo(30_000);
		assertThat(settings.checkIntervalTicks()).isEqualTo(200);
		assertThat(settings.moveThresholdSquared()).isCloseTo(0.01, org.assertj.core.data.Offset.offset(1e-9));
		assertThat(settings.volume()).isEqualTo(1.0);
		assertThat(settings.pitch()).isEqualTo(0.5);
	}

	@Test
	void blankSoundFallsBack() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("announcements.sound-id", "   ");

		assertThat(AfkSettings.load(config).sound()).isEqualTo("entity.enderman.teleport");
	}

	@Test
	void thresholdsSquareForDistanceChecks() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("move-threshold-blocks", 3);

		assertThat(AfkSettings.load(config).moveThresholdSquared()).isEqualTo(9.0);
	}
}
