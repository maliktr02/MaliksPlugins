package dev.maliks.scoreboard.text;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.api.stats.StatsPeriod;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SidebarPlaceholdersTest {

	@Test
	void replacesKnownKeysOnly() {
		String text = SidebarPlaceholders.apply("<gray>Online: %players%/%max_players%",
				Map.of("players", "12", "max_players", "100"));

		assertThat(text).isEqualTo("<gray>Online: 12/100");
	}

	@Test
	void textWithoutPercentSurvivesUntouched() {
		assertThat(SidebarPlaceholders.apply("<gray>plain", Map.of("plain", "x"))).isEqualTo("<gray>plain");
	}

	@Test
	void balanceDetectionScansAllFrames() {
		assertThat(SidebarPlaceholders.needsBalance(List.of("<gray>Hi", "<gold>%balance%"))).isTrue();
		assertThat(SidebarPlaceholders.needsBalance(List.of("<gray>Hi"))).isFalse();
	}

	@Test
	void statsReferencesParseWindowSuffixes() {
		List<SidebarPlaceholders.StatsReference> references = SidebarPlaceholders.statsReferences(List.of(
				"%maliksstats_playtime-seconds%", "%maliksstats_kill.ZOMBIE_weekly%", "%maliksstats_block.STONE_day%"));

		assertThat(references).hasSize(3);
		assertThat(references.get(0).counter()).isEqualTo("playtime-seconds");
		assertThat(references.get(0).period()).isEqualTo(StatsPeriod.ALL);
		assertThat(references.get(1).counter()).isEqualTo("kill.ZOMBIE");
		assertThat(references.get(1).period()).isEqualTo(StatsPeriod.WEEK);
		assertThat(references.get(2).counter()).isEqualTo("block.STONE");
		assertThat(references.get(2).period()).isEqualTo(StatsPeriod.DAY);
	}

	@Test
	void countersEndingInAWindowWordKeepTheirName() {
		List<SidebarPlaceholders.StatsReference> references = SidebarPlaceholders
				.statsReferences(List.of("%maliksstats_holiday%"));

		assertThat(references.get(0).counter()).isEqualTo("holiday");
		assertThat(references.get(0).period()).isEqualTo(StatsPeriod.ALL);
	}

	@Test
	void duplicatesAreReportedOnce() {
		List<SidebarPlaceholders.StatsReference> references = SidebarPlaceholders
				.statsReferences(List.of("%maliksstats_death%", "%maliksstats_death%"));

		assertThat(references).hasSize(1);
	}

	@Test
	void durationCountersFormatAsClocks() {
		assertThat(dev.maliks.scoreboard.values.ValueSource.formatValue("playtime-seconds", 3723)).isEqualTo("1h 02m");
		assertThat(dev.maliks.scoreboard.values.ValueSource.formatValue("playtime-seconds", 125)).isEqualTo("2m 05s");
		assertThat(dev.maliks.scoreboard.values.ValueSource.formatValue("playtime-seconds", 9)).isEqualTo("9s");
		assertThat(dev.maliks.scoreboard.values.ValueSource.formatValue("kill.ZOMBIE", 42)).isEqualTo("42");
	}
}
