package dev.maliks.tab.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.tab.config.TabSettings.NameGroup;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class TabSettingsTest {

	@Test
	void emptyConfigDisablesEverything() {
		TabSettings settings = TabSettings.load(new YamlConfiguration());

		assertThat(settings.header().enabled()).isFalse();
		assertThat(settings.footer().enabled()).isFalse();
		assertThat(settings.namesEnabled()).isFalse();
		assertThat(settings.empty()).isTrue();
	}

	@Test
	void readsFramesAndClampsIntervals() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("header.enabled", true);
		config.set("header.interval-ticks", 1);
		config.set("header.frames", java.util.List.of("first", "  ", "second"));
		config.set("footer.enabled", true);
		config.set("footer.interval-ticks", 99999);
		config.set("footer.frames", java.util.List.of("only"));

		TabSettings settings = TabSettings.load(config);

		assertThat(settings.header().enabled()).isTrue();
		assertThat(settings.header().intervalTicks()).isEqualTo(20);
		assertThat(settings.header().frames()).containsExactly("first", "second");
		assertThat(settings.footer().intervalTicks()).isEqualTo(1200);
	}

	@Test
	void sectionWithoutUsableFramesIsDisabled() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("header.enabled", true);
		config.set("header.frames", java.util.List.of("", "   "));

		TabSettings settings = TabSettings.load(config);

		assertThat(settings.header().enabled()).isFalse();
	}

	@Test
	void frameRotationWrapsAround() {
		TabSettings.Section section = new TabSettings.Section(true, 20, java.util.List.of("a", "b", "c"));

		assertThat(section.frameAt(0)).isEqualTo("a");
		assertThat(section.frameAt(1)).isEqualTo("b");
		assertThat(section.frameAt(3)).isEqualTo("a");
		assertThat(section.frameAt(-1)).isEqualTo("c");
	}

	@Test
	void readsGroupsInOrderAndSkipsInvalidIds() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("names.enabled", true);
		config.set("names.refresh-ticks", 5);
		config.set("names.groups.Admin.prefix", "<red>[A] </red>");
		config.set("names.groups.default.prefix", "<gray>[P] </gray>");
		config.set("names.groups.default.suffix", " <white>*</white>");
		config.set("names.groups.bad id.prefix", "skipped");

		TabSettings settings = TabSettings.load(config);

		assertThat(settings.namesEnabled()).isTrue();
		assertThat(settings.namesRefreshTicks()).isEqualTo(10);
		assertThat(settings.groups()).containsExactly(new NameGroup("admin", "<red>[A] </red>", ""),
				new NameGroup("default", "<gray>[P] </gray>", " <white>*</white>"));
	}

	@Test
	void missingGroupsDisableNames() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("names.enabled", true);

		TabSettings settings = TabSettings.load(config);

		assertThat(settings.namesEnabled()).isFalse();
	}
}
