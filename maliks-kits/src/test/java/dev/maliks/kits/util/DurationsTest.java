package dev.maliks.kits.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DurationsTest {

	@Test
	void formatsDurationsInDaysHoursMinutesAndSeconds() {
		assertThat(Durations.format(0L)).isEqualTo("0s");
		assertThat(Durations.format(-5_000L)).isEqualTo("0s");
		assertThat(Durations.format(1L)).isEqualTo("1s");
		assertThat(Durations.format(59_001L)).isEqualTo("1m");
		assertThat(Durations.format(60_000L)).isEqualTo("1m");
		assertThat(Durations.format(3_600_000L)).isEqualTo("1h");
		assertThat(Durations.format(86_400_000L)).isEqualTo("1d");
		assertThat(Durations.format(90_061_000L)).isEqualTo("1d 1h 1m 1s");
	}
}
