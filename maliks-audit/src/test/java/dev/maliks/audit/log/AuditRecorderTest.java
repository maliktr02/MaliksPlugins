package dev.maliks.audit.log;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.config.AuditSettings;
import dev.maliks.audit.storage.AuditRepository;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuditRecorderTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private AuditRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("recorder.db")));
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

	private AuditRecorder recorder(AuditSettings settings) {
		return new AuditRecorder(repository, settings, Logger.getLogger("audit-test"));
	}

	@Test
	void recordsAreBufferedAndFlushedInBatches() {
		AuditRecorder recorder = recorder(settings(EnumSet.allOf(AuditType.class), 1000, 10));
		UUID player = UUID.randomUUID();
		recorder.record(AuditEvent.player(1L, AuditType.CHAT, "message", player, "Malik", "one"));
		recorder.recordBlock(new BlockChange(2L, player, "Malik", "world", 5, 5, 5, BlockChange.BREAK, "STONE"));

		assertThat(recorder.queued()).isEqualTo(2);
		recorder.flush().join();
		assertThat(recorder.queued()).isZero();

		assertThat(repository.events("Malik", player, EnumSet.of(AuditType.CHAT), 10).join()).hasSize(1);
		assertThat(repository.blockHistory("world", 5, 5, 5, 10).join()).hasSize(1);
	}

	@Test
	void disabledTypesAndNullsAreIgnored() {
		AuditRecorder recorder = recorder(settings(EnumSet.of(AuditType.CHAT), 1000, 10));
		UUID player = UUID.randomUUID();
		recorder.record(null);
		recorder.record(AuditEvent.player(1L, AuditType.COMMAND, "command", player, "Malik", "op me"));
		recorder.record(AuditEvent.player(2L, AuditType.CHAT, "message", player, "Malik", "kept"));
		// Block toggles off: BLOCK_BREAK not in the logged set.
		recorder.recordBlock(new BlockChange(3L, player, "Malik", "world", 1, 1, 1, BlockChange.BREAK, "STONE"));

		assertThat(recorder.queued()).isEqualTo(1);
		recorder.flush().join();
		List<AuditEvent> stored = repository.events("Malik", player, EnumSet.noneOf(AuditType.class), 10).join();
		assertThat(stored).hasSize(1);
		assertThat(stored.getFirst().type()).isEqualTo(AuditType.CHAT);
	}

	@Test
	void customEventsAreAlwaysStored() {
		AuditRecorder recorder = recorder(settings(EnumSet.noneOf(AuditType.class), 1000, 10));
		recorder.record(AuditEvent.system(1L, AuditType.CUSTOM, "shop-sale", "sold"));
		assertThat(recorder.queued()).isEqualTo(1);
	}

	@Test
	void overflowDropsTheOldestAndKeepsTheNewest() {
		AuditRecorder recorder = recorder(settings(EnumSet.allOf(AuditType.class), 3, 3));
		for (int index = 0; index < 10; index++) {
			recorder.record(AuditEvent.system(index, AuditType.CUSTOM, "e" + index, null));
		}
		assertThat(recorder.queued()).isEqualTo(3);
		recorder.flush().join();

		// The three newest survive: e7, e8, e9.
		List<String> actions = storage
				.query("SELECT action FROM audit_events ORDER BY created_at", rs -> rs.getString(1), new Object[0])
				.join();
		assertThat(actions).containsExactly("e7", "e8", "e9");
	}

	@Test
	void flushBlockingDrainsEverything() {
		AuditRecorder recorder = recorder(settings(EnumSet.allOf(AuditType.class), 1000, 2));
		for (int index = 0; index < 5; index++) {
			recorder.record(AuditEvent.system(index, AuditType.CUSTOM, "e" + index, null));
		}
		recorder.flushBlocking();

		assertThat(recorder.queued()).isZero();
		assertThat(storage.query("SELECT COUNT(*) FROM audit_events", rs -> rs.getInt(1), new Object[0]).join())
				.containsExactly(5);
	}

	private static AuditSettings settings(EnumSet<AuditType> logged, int capacity, int batchSize) {
		return new AuditSettings(logged, capacity, 5, batchSize, 0, 60, 10, 50, 10);
	}
}
