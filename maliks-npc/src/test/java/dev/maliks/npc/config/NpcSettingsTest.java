package dev.maliks.npc.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class NpcSettingsTest {

	@Test
	void defaultsAreSane() {
		NpcSettings settings = NpcSettings.load(new YamlConfiguration());

		assertThat(settings.trigger()).isEqualTo(NpcSettings.Trigger.ANY);
		assertThat(settings.cooldownMillis()).isEqualTo(1000);
		assertThat(settings.hologram()).isTrue();
		assertThat(settings.arms()).isTrue();
	}

	@Test
	void triggerIsParsedCaseInsensitively() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("interaction.trigger", "LeFt");

		assertThat(NpcSettings.load(config).trigger()).isEqualTo(NpcSettings.Trigger.LEFT);
	}

	@Test
	void unknownTriggerFallsBackToAnyAndCooldownClamps() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("interaction.trigger", "middle");
		config.set("interaction.cooldown-seconds", -5);
		config.set("npc.hologram", false);
		config.set("npc.arms", false);

		NpcSettings settings = NpcSettings.load(config);

		assertThat(settings.trigger()).isEqualTo(NpcSettings.Trigger.ANY);
		assertThat(settings.cooldownMillis()).isZero();
		assertThat(settings.hologram()).isFalse();
		assertThat(settings.arms()).isFalse();
	}
}
