package dev.maliks.chat.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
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

class ChatRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private ChatRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("chat.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("chat", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new ChatRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void unknownPlayerHasNoStoredChannel() {
		assertThat(repository.find(ALICE).join()).isNull();
	}

	@Test
	void setOverwritesTheStoredChannel() {
		repository.set(ALICE, "global").join();
		repository.set(ALICE, "staff").join();

		assertThat(repository.find(ALICE).join()).isEqualTo("staff");
	}

	@Test
	void deleteForgetsThePlayer() {
		repository.set(ALICE, "local").join();

		assertThat(repository.delete(ALICE).join()).isEqualTo(1);
		assertThat(repository.find(ALICE).join()).isNull();
	}
}
