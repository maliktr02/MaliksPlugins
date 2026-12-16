package dev.maliks.kits.storage;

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

class KitRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private KitRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("kits.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("kits", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new KitRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void tryUseEnforcesCooldownUntilItElapses() {
		UUID player = UUID.randomUUID();
		assertThat(repository.lastUsed(player, "starter").join()).isEqualTo(-1L);
		assertThat(repository.tryUse(player, "starter", 1_000L, 5_000L).join()).isTrue();
		assertThat(repository.lastUsed(player, "starter").join()).isEqualTo(1_000L);

		assertThat(repository.tryUse(player, "starter", 3_000L, 5_000L).join()).isFalse();
		assertThat(repository.tryUse(player, "starter", 5_999L, 5_000L).join()).isFalse();
		assertThat(repository.lastUsed(player, "starter").join()).isEqualTo(1_000L);

		assertThat(repository.tryUse(player, "starter", 6_000L, 5_000L).join()).isTrue();
		assertThat(repository.lastUsed(player, "starter").join()).isEqualTo(6_000L);
		assertThat(repository.usage(player).join()).containsEntry("starter", 6_000L);
	}

	@Test
	void zeroCooldownAlwaysAllowsAndCooldownsArePerPlayerAndKit() {
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		assertThat(repository.tryUse(first, "starter", 100L, 0L).join()).isTrue();
		assertThat(repository.tryUse(first, "starter", 101L, 0L).join()).isTrue();
		assertThat(repository.lastUsed(first, "starter").join()).isEqualTo(101L);
		assertThat(repository.lastUsed(first, "pvp").join()).isEqualTo(-1L);
		assertThat(repository.lastUsed(second, "starter").join()).isEqualTo(-1L);
	}

	@Test
	void clearAndClearAllRemoveUsage() {
		UUID player = UUID.randomUUID();
		repository.tryUse(player, "starter", 100L, 0L).join();
		repository.tryUse(player, "pvp", 200L, 0L).join();

		repository.clear(player, "starter").join();
		assertThat(repository.lastUsed(player, "starter").join()).isEqualTo(-1L);
		assertThat(repository.usage(player).join()).containsOnlyKeys("pvp");

		repository.clearAll(player).join();
		assertThat(repository.usage(player).join()).isEmpty();
	}
}
