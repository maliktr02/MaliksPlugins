package dev.maliks.scoreboard.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ScoreboardSettingsTest {

	@Test
	void emptyConfigStillLoadsUsableDefaults() {
		ScoreboardSettings settings = ScoreboardSettings.load(new YamlConfiguration());

		assertThat(settings.enabled()).isTrue();
		assertThat(settings.refreshTicks()).isEqualTo(40);
		assertThat(settings.defaultLayout()).isEmpty();
		assertThat(settings.groupLayouts()).isEmpty();
		assertThat(settings.truncated()).isFalse();
	}

	@Test
	void singleStringsAndFrameListsBecomeLines() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("layouts.default", List.of("<gray>Fixed", List.of("<aqua>One", "<gold>Two"), "  ", 42));

		ScoreboardSettings settings = ScoreboardSettings.load(config);
		List<ScoreboardSettings.Line> layout = settings.defaultLayout();

		assertThat(layout).hasSize(2);
		assertThat(layout.get(0).frames()).containsExactly("<gray>Fixed");
		assertThat(layout.get(1).frames()).containsExactly("<aqua>One", "<gold>Two");
	}

	@Test
	void framesRotateAndOverflowIsTruncated() {
		YamlConfiguration config = new YamlConfiguration();
		List<String> many = new java.util.ArrayList<>();
		for (int index = 0; index < ScoreboardSettings.MAX_LINES + 4; index++) {
			many.add("line-" + index);
		}
		config.set("layouts.default", many);

		ScoreboardSettings settings = ScoreboardSettings.load(config);

		assertThat(settings.defaultLayout()).hasSize(ScoreboardSettings.MAX_LINES);
		assertThat(settings.truncated()).isTrue();
		assertThat(settings.defaultLayout().get(0).frameAt(0)).isEqualTo("line-0");
	}

	@Test
	void groupLayoutsAreLowerCasedAndSkipEmptyOnes() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("layouts.default", List.of("fallback"));
		config.set("layouts.groups.VIP", List.of("<gold>VIP"));
		config.set("layouts.groups.empty", List.of("   "));
		config.set("layouts.groups.bogus", "not-a-list");

		ScoreboardSettings settings = ScoreboardSettings.load(config);

		assertThat(settings.groupLayouts()).containsOnlyKeys("vip");
		assertThat(settings.layoutFor("VIP")).extracting(line -> line.frameAt(0)).containsExactly("<gold>VIP");
		assertThat(settings.layoutFor("player")).extracting(line -> line.frameAt(0)).containsExactly("fallback");
		assertThat(settings.layoutFor(null)).extracting(line -> line.frameAt(0)).containsExactly("fallback");
	}

	@Test
	void refreshTicksAreClamped() {
		YamlConfiguration low = new YamlConfiguration();
		low.set("refresh-ticks", 1);
		YamlConfiguration high = new YamlConfiguration();
		high.set("refresh-ticks", 100000);

		assertThat(ScoreboardSettings.load(low).refreshTicks()).isEqualTo(10);
		assertThat(ScoreboardSettings.load(high).refreshTicks()).isEqualTo(600);
	}
}
