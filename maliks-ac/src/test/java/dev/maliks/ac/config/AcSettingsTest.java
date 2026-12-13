package dev.maliks.ac.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.api.moderation.PunishmentType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class AcSettingsTest {

	@Test
	void usesDefaultsOnAnEmptyConfig() {
		AcSettings settings = AcSettings.load(new YamlConfiguration());

		assertThat(settings.enabled()).isTrue();
		assertThat(settings.disabledWorlds()).isEmpty();
		assertThat(settings.reach().maxReach()).isEqualTo(3.1);
		assertThat(settings.attackRate().maxCps()).isEqualTo(18);
		assertThat(settings.killaura().maxTargets()).isEqualTo(4);
		assertThat(settings.speed().maxBlocksPerTick()).isEqualTo(0.9);
		assertThat(settings.violations().autoPunish()).isFalse();
		assertThat(settings.violations().autoPunishType()).isEqualTo(PunishmentType.BAN);
	}

	@Test
	void clampsUnsafeValues() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("checks.reach.max-reach", 0.5);
		config.set("checks.attack-rate.max-cps", 0);
		config.set("checks.attack-rate.window-ms", 10);
		config.set("checks.killaura.max-targets", 0);
		config.set("checks.speed.max-blocks-per-tick", -2.0);
		config.set("checks.speed.min-consecutive-moves", 0);
		config.set("violations.decay-seconds", 0);
		config.set("violations.auto-punish.after", 1);

		AcSettings settings = AcSettings.load(config);

		assertThat(settings.reach().maxReach()).isEqualTo(2.0);
		assertThat(settings.attackRate().maxCps()).isEqualTo(1);
		assertThat(settings.attackRate().windowMs()).isEqualTo(100);
		assertThat(settings.killaura().maxTargets()).isEqualTo(2);
		assertThat(settings.speed().maxBlocksPerTick()).isEqualTo(0.1);
		assertThat(settings.speed().minConsecutiveMoves()).isEqualTo(1);
		assertThat(settings.violations().decaySeconds()).isEqualTo(1);
		assertThat(settings.violations().autoPunishAfter()).isEqualTo(2);
	}

	@Test
	void lowerCasesDisabledWorlds() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("checks.disabled-worlds", java.util.List.of("SkyBlock", "CREATIVE"));

		AcSettings settings = AcSettings.load(config);

		assertThat(settings.disabledWorlds()).containsExactly("skyblock", "creative");
	}

	@Test
	void fallsBackToBanOnAnUnknownPunishmentType() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("violations.auto-punish.type", "explode");

		assertThat(AcSettings.load(config).violations().autoPunishType()).isEqualTo(PunishmentType.BAN);
	}
}
