package dev.maliks.moderation.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DurationParserTest {

	@Test
	void parsesSingleUnits() {
		assertThat(DurationParser.parse("30s")).isEqualTo(Duration.ofSeconds(30));
		assertThat(DurationParser.parse("15m")).isEqualTo(Duration.ofMinutes(15));
		assertThat(DurationParser.parse("12h")).isEqualTo(Duration.ofHours(12));
		assertThat(DurationParser.parse("3d")).isEqualTo(Duration.ofDays(3));
		assertThat(DurationParser.parse("2w")).isEqualTo(Duration.ofDays(14));
		assertThat(DurationParser.parse("1mo")).isEqualTo(Duration.ofDays(30));
		assertThat(DurationParser.parse("1y")).isEqualTo(Duration.ofDays(365));
	}

	@Test
	void parsesCombinedUnitsInAnyOrder() {
		assertThat(DurationParser.parse("1d12h")).isEqualTo(Duration.ofHours(36));
		assertThat(DurationParser.parse("1h 30m")).isEqualTo(Duration.ofMinutes(90));
		assertThat(DurationParser.parse("2d3h4m5s"))
				.isEqualTo(Duration.ofDays(2).plusHours(3).plusMinutes(4).plusSeconds(5));
		assertThat(DurationParser.parse("1d12h")).isEqualTo(DurationParser.parse("12h1d"));
	}

	@Test
	void isCaseInsensitive() {
		assertThat(DurationParser.parse("1D12H")).isEqualTo(Duration.ofHours(36));
	}

	@Test
	void rejectsInvalidInput() {
		assertThat(DurationParser.parse(null)).isNull();
		assertThat(DurationParser.parse("")).isNull();
		assertThat(DurationParser.parse("   ")).isNull();
		assertThat(DurationParser.parse("0m")).isNull();
		assertThat(DurationParser.parse("10")).isNull();
		assertThat(DurationParser.parse("5x")).isNull();
		assertThat(DurationParser.parse("1d rubbish")).isNull();
		assertThat(DurationParser.parse("rubbish 1d")).isNull();
		assertThat(DurationParser.parse("-1d")).isNull();
		assertThat(DurationParser.parse("9999999y")).isNull();
	}

	@Test
	void formatsAtMostTwoUnits() {
		assertThat(DurationParser.format(Duration.ofSeconds(45))).isEqualTo("45s");
		assertThat(DurationParser.format(Duration.ofMinutes(90))).isEqualTo("1h 30m");
		assertThat(DurationParser.format(Duration.ofHours(36))).isEqualTo("1d 12h");
		assertThat(DurationParser.format(Duration.ofSeconds(2).plusDays(1))).isEqualTo("1d 2s");
		assertThat(DurationParser.format(Duration.ZERO)).isEqualTo("0s");
		assertThat(DurationParser.format(null)).isEqualTo("permanent");
	}
}
