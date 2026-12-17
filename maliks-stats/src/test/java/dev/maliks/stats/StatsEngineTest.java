package dev.maliks.stats;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.stats.StatEntry;
import dev.maliks.api.stats.StatsPeriod;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.stats.storage.StatsRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StatsEngineTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private StatsEngine engine;

	private static final LocalDate DAY = LocalDate.of(2026, 12, 17);
	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("engine.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("stats", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		engine = new StatsEngine(new StatsRepository(storage), () -> DAY, failure -> {
		});
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void readsSeePendingIncrementsBeforeAnyFlush() {
		engine.increment(ALICE, "block.STONE", 3);
		engine.increment(ALICE, "block.STONE", 4);

		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.ALL).join()).isEqualTo(7);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.DAY).join()).isEqualTo(7);
	}

	@Test
	void flushWritesEveryWindowAndReadsStayStable() {
		engine.increment(ALICE, "block.STONE", 7);
		engine.flush().join();

		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.ALL).join()).isEqualTo(7);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.DAY).join()).isEqualTo(7);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.WEEK).join()).isEqualTo(7);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.MONTH).join()).isEqualTo(7);
		// The day row carries the concrete bucket.
		assertThat(engine.repository().get(ALICE, "block.STONE", "day", "2026-12-17").join()).isEqualTo(7);
	}

	@Test
	void leaderboardMergesStoredAndPendingValues() {
		engine.increment(ALICE, "kill.ZOMBIE", 10);
		engine.flush().join();
		engine.increment(BOB, "kill.ZOMBIE", 15);

		List<StatEntry> top = engine.leaderboard("kill.ZOMBIE", StatsPeriod.ALL, 10).join();
		assertThat(top).extracting(StatEntry::player).containsExactly(BOB, ALICE);
		assertThat(top).extracting(StatEntry::value).containsExactly(15L, 10L);
	}

	@Test
	void countersOfMergesAndSorts() {
		engine.increment(ALICE, "block.STONE", 5);
		engine.increment(ALICE, "death", 9);
		engine.flush().join();
		engine.increment(ALICE, "block.STONE", 6);

		var counters = engine.countersOf(ALICE, StatsPeriod.ALL).join();
		assertThat(counters).extracting(value -> value.counter()).containsExactly("block.STONE", "death");
		assertThat(counters).extracting(value -> value.value()).containsExactly(11L, 9L);
	}

	@Test
	void wipeClearsBufferAndStorage() {
		engine.increment(ALICE, "block.STONE", 5);
		engine.flush().join();
		engine.increment(ALICE, "block.STONE", 2);

		// One logical counter spans four window rows.
		assertThat(engine.wipe(ALICE, null).join()).isEqualTo(4);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.ALL).join()).isZero();
	}

	@Test
	void purgeKeepsCurrentWindowsAndDropsOldOnes() {
		EngineFixture.pastDayRow(engine.repository(), ALICE, 120);

		assertThat(engine.purgeExpired(30)).isEqualTo(1);
		assertThat(engine.get(ALICE, "block.STONE", StatsPeriod.ALL).join()).isEqualTo(120);
	}

	@Test
	void playtimePauseIsRemembered() {
		assertThat(engine.isPlaytimePaused(ALICE)).isFalse();
		engine.setPlaytimePaused(ALICE, true);
		assertThat(engine.isPlaytimePaused(ALICE)).isTrue();
		engine.setPlaytimePaused(ALICE, false);
		assertThat(engine.isPlaytimePaused(ALICE)).isFalse();
	}

	@Test
	void emptyIncrementsAreIgnored() {
		AtomicInteger failures = new AtomicInteger();
		engine = new StatsEngine(new StatsRepository(storage), () -> DAY, failure -> failures.incrementAndGet());

		engine.increment(null, "x", 1);
		engine.increment(ALICE, " ", 1);
		engine.increment(ALICE, "x", 0);
		engine.flush().join();

		assertThat(failures).hasValue(0);
	}

	/** Extra helpers so the purge test can write an old-bucket row directly. */
	static final class EngineFixture {

		static void pastDayRow(StatsRepository repository, UUID player, long value) {
			repository.addAll(List.of(new StatsRepository.Row(player, "block.STONE", "all", "all", value),
					new StatsRepository.Row(player, "block.STONE", "day", "2026-01-05", value))).join();
		}
	}
}
