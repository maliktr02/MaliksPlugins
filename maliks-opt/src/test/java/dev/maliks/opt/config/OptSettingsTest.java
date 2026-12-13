package dev.maliks.opt.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class OptSettingsTest {

	@Test
	void appliesSensibleDefaults() {
		OptSettings settings = OptSettings.load(new YamlConfiguration());

		assertThat(settings.entityLimits().enabled()).isTrue();
		assertThat(settings.entityLimits().monsters()).isEqualTo(32);
		assertThat(settings.entityLimits().animals()).isEqualTo(24);
		assertThat(settings.entityLimits().items()).isEqualTo(200);
		assertThat(settings.entityLimits().total()).isEqualTo(256);
		assertThat(settings.entityLimits().ignoreCustomSpawns()).isTrue();
		assertThat(settings.entityLimits().cullEnabled()).isFalse();
		assertThat(settings.hopperThrottle().enabled()).isTrue();
		assertThat(settings.hopperThrottle().intervalTicks()).isEqualTo(8);
		assertThat(settings.monitor().sampleIntervalTicks()).isEqualTo(20);
		assertThat(settings.monitor().windowSamples()).isEqualTo(15);
	}

	@Test
	void readsConfiguredValues() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("entity-limits.enabled", false);
		config.set("entity-limits.monsters", 5);
		config.set("entity-limits.items", 0);
		config.set("entity-limits.disabled-worlds", List.of("SkyBlock", "Creative"));
		config.set("entity-limits.cull.enabled", true);
		config.set("entity-limits.cull.interval-seconds", 120);
		config.set("entity-limits.cull.max-removals-per-cycle", 250);
		config.set("hopper-throttle.enabled", false);
		config.set("hopper-throttle.interval-ticks", 20);
		config.set("monitor.sample-interval-ticks", 10);
		config.set("monitor.window-samples", 30);

		OptSettings settings = OptSettings.load(config);

		assertThat(settings.entityLimits().enabled()).isFalse();
		assertThat(settings.entityLimits().monsters()).isEqualTo(5);
		assertThat(settings.entityLimits().items()).isEqualTo(-1);
		assertThat(settings.entityLimits().disabledWorlds()).containsExactly("skyblock", "creative");
		assertThat(settings.entityLimits().cullEnabled()).isTrue();
		assertThat(settings.entityLimits().cullIntervalSeconds()).isEqualTo(120);
		assertThat(settings.entityLimits().cullMaxRemovalsPerCycle()).isEqualTo(250);
		assertThat(settings.hopperThrottle().enabled()).isFalse();
		assertThat(settings.hopperThrottle().intervalTicks()).isEqualTo(20);
		assertThat(settings.monitor().sampleIntervalTicks()).isEqualTo(10);
		assertThat(settings.monitor().windowSamples()).isEqualTo(30);
	}

	@Test
	void clampsBrokenValues() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("hopper-throttle.interval-ticks", -3);
		config.set("monitor.sample-interval-ticks", 0);
		config.set("monitor.window-samples", -1);
		config.set("entity-limits.cull.interval-seconds", 1);
		config.set("entity-limits.cull.max-removals-per-cycle", 0);

		OptSettings settings = OptSettings.load(config);

		assertThat(settings.hopperThrottle().intervalTicks()).isZero();
		assertThat(settings.monitor().sampleIntervalTicks()).isEqualTo(1);
		assertThat(settings.monitor().windowSamples()).isEqualTo(1);
		assertThat(settings.entityLimits().cullIntervalSeconds()).isEqualTo(10);
		assertThat(settings.entityLimits().cullMaxRemovalsPerCycle()).isEqualTo(1);
	}
}
