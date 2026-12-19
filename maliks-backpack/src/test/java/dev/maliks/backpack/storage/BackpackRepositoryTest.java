package dev.maliks.backpack.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.backpack.MaliksBackpackPlugin;
import dev.maliks.backpack.storage.BackpackRepository.SlotItem;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackpackRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private BackpackRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("backpack.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("backpack", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new BackpackRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void savesReplaceAndStayScopedPerOwnerAndBackpack() {
		repository.save(ALICE, "default", List.of(new SlotItem(0, "a0"), new SlotItem(5, "a5"))).join();
		repository.save(ALICE, "gold", List.of(new SlotItem(2, "g2"))).join();
		repository.save(BOB, "default", List.of(new SlotItem(1, "b1"))).join();

		assertThat(repository.load(ALICE, "default").join()).extracting(SlotItem::slot, SlotItem::blob).containsExactly(
				org.assertj.core.groups.Tuple.tuple(0, "a0"), org.assertj.core.groups.Tuple.tuple(5, "a5"));
		assertThat(repository.load(ALICE, "gold").join()).extracting(SlotItem::blob).containsExactly("g2");
		assertThat(repository.load(BOB, "default").join()).extracting(SlotItem::blob).containsExactly("b1");

		// A second save is the last writer: old rows are gone, gaps are fine.
		repository.save(ALICE, "default", List.of(new SlotItem(30, "a30"))).join();
		assertThat(repository.load(ALICE, "default").join()).extracting(SlotItem::slot).containsExactly(30);

		// Saving an empty window clears the backpack completely.
		repository.save(ALICE, "default", List.of()).join();
		assertThat(repository.load(ALICE, "default").join()).isEmpty();
	}

	@Test
	void windowsWidenToShowStoredRowsBeyondTheConfiguredSize() {
		List<SlotItem> rows = List.of(new SlotItem(0, "a"), new SlotItem(40, "b"));

		assertThat(MaliksBackpackPlugin.effectiveSize(18, rows)).isEqualTo(45);
		assertThat(MaliksBackpackPlugin.effectiveSize(54, rows)).isEqualTo(54);
		assertThat(MaliksBackpackPlugin.effectiveSize(9, List.of())).isEqualTo(9);
	}
}
