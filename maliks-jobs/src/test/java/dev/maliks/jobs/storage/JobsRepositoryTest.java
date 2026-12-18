package dev.maliks.jobs.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.jobs.storage.JobsRepository.Row;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JobsRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JobsRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("jobs.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("jobs", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new JobsRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void progressRoundTripsPerPlayerAndJob() {
		repository.saveAll(
				List.of(new Row(ALICE, "miner", 40, 1), new Row(ALICE, "hunter", 5, 0), new Row(BOB, "miner", 999, 9)))
				.join();

		assertThat(repository.loadAll(ALICE).join()).extracting(Row::job, Row::xp, Row::level)
				.containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("miner", 40L, 1),
						org.assertj.core.groups.Tuple.tuple("hunter", 5L, 0));
		assertThat(repository.loadAll(BOB).join()).singleElement()
				.satisfies(row -> assertThat(row.xp()).isEqualTo(999));
	}

	@Test
	void saveAllOverwritesTheSameRow() {
		repository.saveAll(List.of(new Row(ALICE, "miner", 40, 1))).join();
		repository.saveAll(List.of(new Row(ALICE, "miner", 250, 3))).join();

		assertThat(repository.loadAll(ALICE).join()).singleElement().satisfies(row -> {
			assertThat(row.xp()).isEqualTo(250);
			assertThat(row.level()).isEqualTo(3);
		});
	}

	@Test
	void selectionSetReplaceAndDelete() {
		assertThat(repository.findSelection(ALICE).join()).isNull();

		repository.setSelection(ALICE, "miner").join();
		assertThat(repository.findSelection(ALICE).join()).isEqualTo("miner");

		repository.setSelection(ALICE, "hunter").join();
		assertThat(repository.findSelection(ALICE).join()).isEqualTo("hunter");

		assertThat(repository.deleteSelection(ALICE).join()).isEqualTo(1);
		assertThat(repository.findSelection(ALICE).join()).isNull();
	}

	@Test
	void emptySavesAreNoOps() {
		repository.saveAll(List.of()).join();

		assertThat(repository.loadAll(ALICE).join()).isEmpty();
	}
}
