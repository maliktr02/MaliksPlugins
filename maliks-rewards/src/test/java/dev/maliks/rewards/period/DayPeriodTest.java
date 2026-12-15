package dev.maliks.rewards.period;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DayPeriodTest {

	@Test
	void resetHourShiftsThePeriodDate() {
		DayPeriod period = new DayPeriod(ZoneId.of("UTC"), 4);

		assertThat(period.dailyKey(Instant.parse("2026-12-15T03:59:59Z"))).isEqualTo("2026-12-14");
		assertThat(period.dailyKey(Instant.parse("2026-12-15T04:00:00Z"))).isEqualTo("2026-12-15");
	}

	@Test
	void weeklyKeysUseIsoWeeks() {
		DayPeriod period = new DayPeriod(ZoneId.of("UTC"), 0);

		assertThat(period.weeklyKey(Instant.parse("2026-12-15T12:00:00Z"))).isEqualTo("2026-W51");
		assertThat(period.weeklyKey(Instant.parse("2026-01-01T12:00:00Z"))).isEqualTo("2026-W01");
		assertThat(period.weeklyKey(Instant.parse("2025-12-29T12:00:00Z"))).isEqualTo("2026-W01");
	}

	@Test
	void monthlyAndOnceKeys() {
		DayPeriod period = new DayPeriod(ZoneId.of("UTC"), 0);
		Instant instant = Instant.parse("2026-03-05T12:00:00Z");

		assertThat(period.key(PeriodType.MONTHLY, instant)).isEqualTo("2026-03");
		assertThat(period.key(PeriodType.ONCE, instant)).isEqualTo("once");
	}

	@Test
	void previousDailyKeyCrossesMonthBoundary() {
		DayPeriod period = new DayPeriod(ZoneId.of("UTC"), 0);

		assertThat(period.previousDailyKey("2026-03-01")).isEqualTo("2026-02-28");
	}
}
