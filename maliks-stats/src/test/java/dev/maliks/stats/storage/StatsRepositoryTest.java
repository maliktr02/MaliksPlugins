package dev.maliks.stats.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.api.stats.StatEntry;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StatsRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private StatsRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("stats.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("stats", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new StatsRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private StatsRepository.Row row(UUID player, String counter, String period, String bucket, long delta) {
		return new StatsRepository.Row(player, counter, period, bucket, delta);
	}

	@Test
	void unknownRowReadsZero() {
		assertThat(repository.get(ALICE, "block.STONE", "all", "all").join()).isZero();
	}

	@Test
	void addAllAccumulatesOnTheSameRow() {
		repository.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 4))).join();
		repository.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 6), row(ALICE, "death", "all", "all", 1)))
				.join();

		assertThat(repository.get(ALICE, "block.STONE", "all", "all").join()).isEqualTo(10);
		assertThat(repository.get(ALICE, "death", "all", "all").join()).isEqualTo(1);
	}

	@Test
	void windowsAreIndependentRows() {
		repository.addAll(List.of(row(ALICE, "kill.ZOMBIE", "all", "all", 30),
				row(ALICE, "kill.ZOMBIE", "day", "2026-12-17", 5), row(ALICE, "kill.ZOMBIE", "week", "2026-W51", 12)))
				.join();

		assertThat(repository.get(ALICE, "kill.ZOMBIE", "all", "all").join()).isEqualTo(30);
		assertThat(repository.get(ALICE, "kill.ZOMBIE", "day", "2026-12-17").join()).isEqualTo(5);
		assertThat(repository.get(ALICE, "kill.ZOMBIE", "week", "2026-W51").join()).isEqualTo(12);
		assertThat(repository.get(ALICE, "kill.ZOMBIE", "month", "2026-11").join()).isZero();
	}

	@Test
	void topOrdersByValueDescAndLimits() {
		repository
				.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 10), row(BOB, "block.STONE", "all", "all", 40)))
				.join();
		repository.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 50))).join();

		List<StatEntry> top = repository.top("block.STONE", "all", "all", 10).join();
		assertThat(top).extracting(StatEntry::player).containsExactly(ALICE, BOB);
		assertThat(top).extracting(StatEntry::value).containsExactly(60L, 40L);

		assertThat(repository.top("block.STONE", "all", "all", 1).join()).hasSize(1);
	}

	@Test
	void countersOfSkipsOtherWindowsAndZeroes() {
		repository.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 3), row(ALICE, "death", "all", "all", 2),
				row(ALICE, "day-only", "day", "2026-12-17", 9))).join();

		assertThat(repository.countersOf(ALICE, "all", "all", 10).join()).extracting(value -> value.counter())
				.containsExactly("block.STONE", "death");
	}

	@Test
	void distinctCountersIsAlphabetical() {
		repository.addAll(List.of(row(ALICE, "join", "all", "all", 1), row(BOB, "block.STONE", "all", "all", 1)))
				.join();

		assertThat(repository.distinctCounters(10).join()).containsExactly("block.STONE", "join");
	}

	@Test
	void wipeRemovesOneCounterOrEverything() {
		repository.addAll(List.of(row(ALICE, "block.STONE", "all", "all", 1), row(ALICE, "death", "all", "all", 1)))
				.join();

		assertThat(repository.wipe(ALICE, "death").join()).isEqualTo(1);
		assertThat(repository.get(ALICE, "death", "all", "all").join()).isZero();
		assertThat(repository.get(ALICE, "block.STONE", "all", "all").join()).isEqualTo(1);

		assertThat(repository.wipe(ALICE, null).join()).isEqualTo(1);
		assertThat(repository.get(ALICE, "block.STONE", "all", "all").join()).isZero();
	}

	@Test
	void purgeRemovesOnlyOlderBucketsOfOnePeriod() {
		repository
				.addAll(List.of(row(ALICE, "block.STONE", "day", "2026-01-05", 1),
						row(ALICE, "block.STONE", "day", "2026-12-17", 1), row(ALICE, "block.STONE", "all", "all", 2)))
				.join();

		assertThat(repository.purge("day", "2026-12-01").join()).isEqualTo(1);
		assertThat(repository.get(ALICE, "block.STONE", "day", "2026-12-17").join()).isEqualTo(1);
		assertThat(repository.get(ALICE, "block.STONE", "all", "all").join()).isEqualTo(2);
	}
}
