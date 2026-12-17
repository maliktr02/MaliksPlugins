package dev.maliks.chat.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ChatSettingsTest {

	@Test
	void emptyConfigYieldsOneGlobalChannel() {
		ChatSettings settings = ChatSettings.load(new YamlConfiguration());

		assertThat(settings.channels()).containsOnlyKeys("global");
		assertThat(settings.defaultChannel().id()).isEqualTo("global");
		assertThat(settings.defaultChannel().isDefault()).isTrue();
		assertThat(settings.mentions().enabled()).isTrue();
	}

	@Test
	void channelsAreParsedAndNormalised() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("default-channel", "STAFF");
		config.set("channels.Staff.display", "<red>Staff</red>");
		config.set("channels.Staff.format", "({channel}) <player>: <message>");
		config.set("channels.Staff.radius", 999);
		config.set("channels.Staff.group-formats.Admin", "<gold><player></gold>: <message>");

		ChatSettings settings = ChatSettings.load(config);
		ChatSettings.Channel staff = settings.channel("staff").orElseThrow();

		assertThat(staff.plainDisplay()).isEqualTo("Staff");
		assertThat(staff.radius()).isEqualTo(512);
		assertThat(staff.permission()).isEqualTo("maliks.chat.channel.staff");
		assertThat(staff.formatFor("ADMIN")).isEqualTo("<gold><player></gold>: <message>");
		assertThat(staff.formatFor("player")).isEqualTo("({channel}) <player>: <message>");
		assertThat(settings.defaultChannel().id()).isEqualTo("staff");
	}

	@Test
	void invalidChannelIdsAreSkipped() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("channels.bad$name.display", "<red>Nope</red>");
		config.set("channels.way-too-long-channel-name.display", "Nope");
		config.set("channels.okay.display", "Okay");

		ChatSettings settings = ChatSettings.load(config);

		assertThat(settings.channels()).containsOnlyKeys("okay");
	}

	@Test
	void missingDefaultFallsBackToFirstChannelAndBlanksGetFallbackFormat() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("default-channel", "ghost");
		config.set("channels.alpha.display", "Alpha");
		config.set("channels.beta.format", "   ");

		ChatSettings settings = ChatSettings.load(config);

		assertThat(settings.defaultChannel().id()).isEqualTo("alpha");
		assertThat(settings.channel("beta").orElseThrow().format()).isEqualTo(ChatSettings.FALLBACK_FORMAT);
	}

	@Test
	void mentionValuesAreClamped() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("mentions.volume", 12);
		config.set("mentions.pitch", -3);

		ChatSettings settings = ChatSettings.load(config);

		assertThat(settings.mentions().volume()).isEqualTo(1.0);
		assertThat(settings.mentions().pitch()).isEqualTo(0.5);
	}
}
