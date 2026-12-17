package dev.maliks.bridge.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BridgeSettingsTest {

	@Test
	void defaultsFeedPunishmentsOnlyToTheMainChannel() {
		BridgeSettings settings = BridgeSettings.load(new YamlConfiguration());

		assertThat(settings.punishments()).isTrue();
		assertThat(settings.chat()).isFalse();
		assertThat(settings.channel()).isNull();
		assertThat(settings.formatApplied()).contains("{actor}").contains("{verb}");
		assertThat(settings.formatRevoked()).contains("{type}");
		assertThat(settings.formatChat()).contains("{player}").contains("{message}");
	}

	@Test
	void blankChannelAndBlankFormatsFallBack() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("discord.channel", "   ");
		config.set("formats.punishment-applied", "");
		config.set("formats.chat", "");

		BridgeSettings settings = BridgeSettings.load(config);

		assertThat(settings.channel()).isNull();
		assertThat(settings.formatApplied()).isEqualTo(BridgeSettings.load(new YamlConfiguration()).formatApplied());
		assertThat(settings.formatChat()).isEqualTo(BridgeSettings.load(new YamlConfiguration()).formatChat());
	}

	@Test
	void explicitValuesAreKept() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("discord.punishments", false);
		config.set("discord.chat", true);
		config.set("discord.channel", "staff");
		config.set("formats.punishment-applied", "{target} {verb}");

		BridgeSettings settings = BridgeSettings.load(config);

		assertThat(settings.punishments()).isFalse();
		assertThat(settings.chat()).isTrue();
		assertThat(settings.channel()).isEqualTo("staff");
		assertThat(settings.formatApplied()).isEqualTo("{target} {verb}");
	}
}
