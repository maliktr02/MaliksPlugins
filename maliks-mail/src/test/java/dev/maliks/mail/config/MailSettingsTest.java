package dev.maliks.mail.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MailSettingsTest {

	@Test
	void defaultsMatchShippedConfig() {
		MailSettings settings = MailSettings.load(new YamlConfiguration());

		assertThat(settings.maxBodyLength()).isEqualTo(256);
		assertThat(settings.pageSize()).isEqualTo(8);
		assertThat(settings.notifyOnJoin()).isTrue();
	}

	@Test
	void valuesAreClampedIntoUsableRanges() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("max-body-length", 99_999);
		config.set("page-size", 0);
		config.set("notify-on-join", false);

		MailSettings settings = MailSettings.load(config);

		assertThat(settings.maxBodyLength()).isEqualTo(1000);
		assertThat(settings.pageSize()).isEqualTo(1);
		assertThat(settings.notifyOnJoin()).isFalse();

		config.set("max-body-length", 1);
		config.set("page-size", -5);
		assertThat(MailSettings.load(config).maxBodyLength()).isEqualTo(10);
		assertThat(MailSettings.load(config).pageSize()).isEqualTo(1);
	}
}
