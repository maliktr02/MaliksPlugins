package dev.maliks.npc.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.npc.NpcAction;
import dev.maliks.npc.NpcDefinition;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private NpcRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("npc.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("npc", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new NpcRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private static NpcDefinition definition(String id) {
		return new NpcDefinition(id, "<white>" + id, "Malik", NpcAction.PLAYER, "shop farming", "world", 10.5, 64.0,
				-20.25, 90.0);
	}

	@Test
	void emptyTableLoadsNothing() {
		assertThat(repository.loadAll().join()).isEmpty();
	}

	@Test
	void upsertInsertsThenOverwrites() {
		repository.upsert(definition("quest_giver")).join();

		NpcDefinition changed = new NpcDefinition("quest_giver", "<gold>Quest Giver</gold>", null, NpcAction.MESSAGE,
				"<green>Hi!</green>", "world_nether", 1.0, 70.0, 2.0, 180.0);
		repository.upsert(changed).join();

		List<NpcDefinition> rows = repository.loadAll().join();
		assertThat(rows).hasSize(1);
		assertThat(rows.getFirst().name()).isEqualTo("<gold>Quest Giver</gold>");
		assertThat(rows.getFirst().skin()).isNull();
		assertThat(rows.getFirst().action()).isEqualTo(NpcAction.MESSAGE);
		assertThat(rows.getFirst().data()).isEqualTo("<green>Hi!</green>");
		assertThat(rows.getFirst().world()).isEqualTo("world_nether");
		assertThat(rows.getFirst().yaw()).isEqualTo(180.0);
	}

	@Test
	void loadAllIsOrderedAndSurvivesRoundTrip() {
		repository.upsert(definition("zed")).join();
		repository.upsert(definition("alpha")).join();

		List<NpcDefinition> rows = repository.loadAll().join();

		assertThat(rows).extracting(NpcDefinition::id).containsExactly("alpha", "zed");
		NpcDefinition row = rows.getFirst();
		assertThat(row.name()).isEqualTo("<white>alpha");
		assertThat(row.skin()).isEqualTo("Malik");
		assertThat(row.action()).isEqualTo(NpcAction.PLAYER);
		assertThat(row.data()).isEqualTo("shop farming");
		assertThat(row.x()).isEqualTo(10.5);
		assertThat(row.y()).isEqualTo(64.0);
		assertThat(row.z()).isEqualTo(-20.25);
	}

	@Test
	void deleteRemovesOnlyTheGivenId() {
		repository.upsert(definition("keep")).join();
		repository.upsert(definition("drop")).join();

		assertThat(repository.delete("drop").join()).isEqualTo(1);
		assertThat(repository.delete("missing").join()).isZero();

		assertThat(repository.loadAll().join()).extracting(NpcDefinition::id).containsExactly("keep");
	}
}
