package dev.maliks.rewards.daily;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.claim.JdbcClaimService;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.rewards.api.DailyClaimStatus;
import dev.maliks.rewards.config.DailyConfig;
import dev.maliks.rewards.config.Grant;
import dev.maliks.rewards.config.StreakTier;
import dev.maliks.rewards.period.DayPeriod;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DailyRewardServiceTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcClaimService claims;
	private JdbcStreakStore streaks;
	private final List<String> sources = new ArrayList<>();
	private final List<BigDecimal> paid = new ArrayList<>();

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("rewards.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("core", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__claims.sql")));
		storage.applyMigrations("rewards", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		claims = new JdbcClaimService(storage);
		streaks = new JdbcStreakStore(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private DailyRewardService service(Clock clock, DailyConfig config) {
		DayPeriod periods = new DayPeriod(ZoneId.of("UTC"), config.resetHour());
		return new DailyRewardService(claims, streaks, config, periods, clock, null,
				(player, source, grant, values) -> {
					sources.add(source);
					paid.add(grant.money());
				});
	}

	private static DailyConfig config() {
		return new DailyConfig(true, 0, "", Grant.money(new BigDecimal("100")),
				List.of(new StreakTier(2, Grant.money(new BigDecimal("25"))),
						new StreakTier(3, Grant.money(new BigDecimal("50")))));
	}

	private static Clock clockAt(String instant) {
		return Clock.fixed(Instant.parse(instant), ZoneId.of("UTC"));
	}

	@Test
	void firstClaimPaysBaseAndRepeatsAreRejected() {
		DailyRewardService service = service(clockAt("2026-12-15T10:00:00Z"), config());
		UUID player = UUID.randomUUID();

		assertThat(service.claim(player).join().status()).isEqualTo(DailyClaimStatus.CLAIMED);
		assertThat(service.claim(player).join().status()).isEqualTo(DailyClaimStatus.ALREADY_CLAIMED);
		assertThat(sources).containsExactly("daily");
		assertThat(paid).containsExactly(new BigDecimal("100"));
		assertThat(service.status(player).join().streak()).isEqualTo(1);
		assertThat(service.status(player).join().claimedToday()).isTrue();
	}

	@Test
	void consecutiveDaysIncreaseStreakAndApplyTiers() {
		UUID player = UUID.randomUUID();

		DailyRewardService day1 = service(clockAt("2026-12-15T10:00:00Z"), config());
		assertThat(day1.claim(player).join().streak()).isEqualTo(1);
		DailyRewardService day2 = service(clockAt("2026-12-16T10:00:00Z"), config());
		assertThat(day2.claim(player).join().streak()).isEqualTo(2);
		DailyRewardService day3 = service(clockAt("2026-12-17T10:00:00Z"), config());
		assertThat(day3.claim(player).join().streak()).isEqualTo(3);

		assertThat(paid).containsExactly(new BigDecimal("100"), new BigDecimal("125"), new BigDecimal("175"));
	}

	@Test
	void missedDayResetsStreak() {
		UUID player = UUID.randomUUID();
		service(clockAt("2026-12-15T10:00:00Z"), config()).claim(player).join();
		DailyRewardService later = service(clockAt("2026-12-17T10:00:00Z"), config());

		assertThat(later.claim(player).join().streak()).isEqualTo(1);
		assertThat(paid).containsExactly(new BigDecimal("100"), new BigDecimal("100"));
	}

	@Test
	void disabledDailyDoesNotPay() {
		DailyConfig disabled = new DailyConfig(false, 0, "", Grant.money(BigDecimal.TEN), List.of());
		DailyRewardService service = service(clockAt("2026-12-15T10:00:00Z"), disabled);
		UUID player = UUID.randomUUID();

		assertThat(service.claim(player).join().status()).isEqualTo(DailyClaimStatus.DISABLED);
		assertThat(sources).isEmpty();
	}

	@Test
	void permissionGateBlocksClaim() {
		DailyConfig gated = new DailyConfig(true, 0, "maliks.rewards.vip", Grant.money(BigDecimal.TEN), List.of());
		DailyRewardService service = service(clockAt("2026-12-15T10:00:00Z"), gated);
		UUID player = UUID.randomUUID();

		assertThat(service.claim(player).join().status()).isEqualTo(DailyClaimStatus.NO_PERMISSION);
		assertThat(sources).isEmpty();
	}

	@Test
	void concurrentClaimsGrantOnce() {
		DailyRewardService service = service(clockAt("2026-12-15T10:00:00Z"), config());
		UUID player = UUID.randomUUID();
		AtomicReference<Integer> claimed = new AtomicReference<>(0);
		List<java.util.concurrent.CompletableFuture<?>> futures = new ArrayList<>();
		for (int index = 0; index < 10; index++) {
			futures.add(service.claim(player).thenAccept(result -> {
				if (result.status() == DailyClaimStatus.CLAIMED) {
					claimed.updateAndGet(value -> value + 1);
				}
			}));
		}
		java.util.concurrent.CompletableFuture.allOf(futures.toArray(java.util.concurrent.CompletableFuture[]::new))
				.join();

		assertThat(claimed.get()).isEqualTo(1);
		assertThat(sources).hasSize(1);
	}
}
