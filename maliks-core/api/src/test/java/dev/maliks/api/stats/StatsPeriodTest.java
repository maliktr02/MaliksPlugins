package dev.maliks.api.stats;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class StatsPeriodTest {

	@Test
	void lifetimeBucketIsConstant() {
		assertThat(StatsPeriod.ALL.bucket(LocalDate.of(2026, 12, 17))).isEqualTo("all");
	}

	@Test
	void dayBucketIsIsoDate() {
		assertThat(StatsPeriod.DAY.bucket(LocalDate.of(2026, 3, 5))).isEqualTo("2026-03-05");
	}

	@Test
	void monthBucketPads() {
		assertThat(StatsPeriod.MONTH.bucket(LocalDate.of(2026, 1, 31))).isEqualTo("2026-01");
	}

	@Test
	void weekBucketUsesIsoWeekBasedYear() {
		// 2026-01-01 is a Thursday: ISO week 1 of week-based year 2026.
		assertThat(StatsPeriod.WEEK.bucket(LocalDate.of(2026, 1, 1))).isEqualTo("2026-W01");
		// 2027-01-01 is a Friday inside the last ISO week of 2026 (a 53-week year).
		assertThat(StatsPeriod.WEEK.bucket(LocalDate.of(2027, 1, 1))).isEqualTo("2026-W53");
	}

	@Test
	void dayBucketsSortLexicographicallyLikeTheirDates() {
		assertThat(StatsPeriod.DAY.bucket(LocalDate.of(2026, 9, 9)))
				.isLessThan(StatsPeriod.DAY.bucket(LocalDate.of(2026, 10, 1)));
		assertThat(StatsPeriod.WEEK.bucket(LocalDate.of(2026, 9, 28)))
				.isLessThan(StatsPeriod.WEEK.bucket(LocalDate.of(2026, 10, 5)));
	}

	@Test
	void parseAcceptsCommonAliases() {
		assertThat(StatsPeriod.parse("ALL")).isEqualTo(StatsPeriod.ALL);
		assertThat(StatsPeriod.parse("daily")).isEqualTo(StatsPeriod.DAY);
		assertThat(StatsPeriod.parse("today")).isEqualTo(StatsPeriod.DAY);
		assertThat(StatsPeriod.parse("Weekly")).isEqualTo(StatsPeriod.WEEK);
		assertThat(StatsPeriod.parse("month")).isEqualTo(StatsPeriod.MONTH);
		assertThat(StatsPeriod.parse("nonsense")).isNull();
		assertThat(StatsPeriod.parse(null)).isNull();
	}

	@Test
	void keysAreLowerCase() {
		assertThat(StatsPeriod.WEEK.key()).isEqualTo("week");
	}
}
