package dev.maliks.audit.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.log.BlockChange;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuditRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private AuditRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("audit.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("audit", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new AuditRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void eventsAreStoredAndQueriedNewestFirst() {
		UUID player = UUID.randomUUID();
		repository.insertEvents(List.of(AuditEvent.player(1_000L, AuditType.SESSION, "join", player, "Malik", null),
				AuditEvent.player(2_000L, AuditType.CHAT, "message", player, "Malik", "hello world"))).join();

		List<AuditEvent> events = repository.events("Malik", player, EnumSet.noneOf(AuditType.class), 10).join();
		assertThat(events).hasSize(2);
		assertThat(events.getFirst().createdAt()).isEqualTo(2_000L);
		assertThat(events.getFirst().details()).isEqualTo("hello world");
		assertThat(events.get(1).type()).isEqualTo(AuditType.SESSION);
	}

	@Test
	void typeFilterLimitsAndNameOnlyLookupWork() {
		UUID player = UUID.randomUUID();
		repository.insertEvents(List.of(AuditEvent.player(1L, AuditType.COMMAND, "command", player, "Malik", "gam"),
				AuditEvent.player(2L, AuditType.CHAT, "message", player, "Malik", "hi"),
				AuditEvent.player(3L, AuditType.CHAT, "message", player, "Malik", "again"))).join();

		List<AuditEvent> chats = repository.events("Malik", player, EnumSet.of(AuditType.CHAT), 10).join();
		assertThat(chats).hasSize(2);

		List<AuditEvent> limited = repository.events("Malik", player, EnumSet.noneOf(AuditType.class), 2).join();
		assertThat(limited).hasSize(2);

		// A lookup by name with no known uuid still matches the stored rows.
		List<AuditEvent> byName = repository.events("Malik", null, EnumSet.noneOf(AuditType.class), 10).join();
		assertThat(byName).hasSize(3);
		assertThat(repository.events("Nobody", null, EnumSet.noneOf(AuditType.class), 10).join()).isEmpty();
	}

	@Test
	void systemEventsPersistWithoutActorOrLocation() {
		repository.insertEvents(List.of(AuditEvent.system(5L, AuditType.CUSTOM, "shop-buy", "sold 3 diamonds"))).join();
		List<AuditEvent> events = repository.events("system", null, EnumSet.of(AuditType.CUSTOM), 5).join();
		// actor_name is null for system events, so a name query does not match;
		// verify the row is stored by clearing the name filter through a broad query.
		assertThat(events).isEmpty();

		List<String> stored = storage.query("SELECT type || '|' || action || '|' || details FROM audit_events",
				rs -> rs.getString(1), new Object[0]).join();
		assertThat(stored).containsExactly("custom|shop-buy|sold 3 diamonds");
	}

	@Test
	void blockHistoryIsStoredAndQueriedByPosition() {
		UUID player = UUID.randomUUID();
		repository
				.insertBlocks(List.of(
						new BlockChange(1_000L, player, "Malik", "world", 10, 64, -5, BlockChange.BREAK, "STONE"),
						new BlockChange(2_000L, player, "Malik", "world", 10, 64, -5, BlockChange.PLACE, "COBBLESTONE"),
						new BlockChange(3_000L, player, "Malik", "world", 99, 64, 99, BlockChange.BREAK, "OAK_LOG")))
				.join();

		List<BlockChange> at = repository.blockHistory("world", 10, 64, -5, 10).join();
		assertThat(at).hasSize(2);
		assertThat(at.getFirst().createdAt()).isEqualTo(2_000L);
		assertThat(at.getFirst().material()).isEqualTo("COBBLESTONE");
		assertThat(at.get(1).action()).isEqualTo(BlockChange.BREAK);
	}

	@Test
	void purgeRemovesOnlyOldRows() {
		UUID player = UUID.randomUUID();
		repository.insertEvents(List.of(AuditEvent.player(1_000L, AuditType.CHAT, "message", player, "Malik", "old"),
				AuditEvent.player(9_000L, AuditType.CHAT, "message", player, "Malik", "new"))).join();
		repository
				.insertBlocks(
						List.of(new BlockChange(500L, player, "Malik", "world", 1, 1, 1, BlockChange.BREAK, "DIRT"),
								new BlockChange(9_000L, player, "Malik", "world", 2, 2, 2, BlockChange.PLACE, "DIRT")))
				.join();

		assertThat(repository.purgeEvents(5_000L).join()).isEqualTo(1);
		assertThat(repository.purgeBlocks(5_000L).join()).isEqualTo(1);

		assertThat(repository.events("Malik", player, EnumSet.noneOf(AuditType.class), 10).join())
				.allMatch(event -> event.createdAt() >= 5_000L);
		assertThat(repository.blockHistory("world", 2, 2, 2, 10).join()).hasSize(1);
		assertThat(repository.blockHistory("world", 1, 1, 1, 10).join()).isEmpty();
	}

	@Test
	void emptyBatchesAreNoOps() {
		assertThat(repository.insertEvents(List.of()).join()).isNull();
		assertThat(repository.insertBlocks(List.of()).join()).isNull();
	}
}
