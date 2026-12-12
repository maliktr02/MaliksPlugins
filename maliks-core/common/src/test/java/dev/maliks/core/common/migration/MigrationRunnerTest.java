package dev.maliks.core.common.migration;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigrationRunnerTest {

	@TempDir
	Path tempDir;

	private DataSource dataSource;
	private MigrationRunner runner;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("migrations.db")));
		runner = new MigrationRunner(dataSource, Logger.getLogger("MigrationRunnerTest"));
	}

	@AfterEach
	void tearDown() {
		((com.zaxxer.hikari.HikariDataSource) dataSource).close();
	}

	@Test
	void appliesMigrationsOnceAndTracksThem() throws SQLException {
		List<Migration> migrations = List.of(new Migration(1, "test-migration/V1.sql"));

		int first = runner.run("test", getClass().getClassLoader(), migrations);
		int second = runner.run("test", getClass().getClassLoader(), migrations);

		assertThat(first).isEqualTo(1);
		assertThat(second).isZero();
		assertThat(tableExists("demo")).isTrue();
	}

	@Test
	void appliesOnlyNewVersions() throws SQLException {
		int applied = runner.run("multi", getClass().getClassLoader(),
				List.of(new Migration(1, "test-migration/V1.sql"), new Migration(2, "test-migration/V2.sql")));

		assertThat(applied).isEqualTo(2);
		assertThat(tableExists("demo")).isTrue();
		assertThat(tableExists("demo_extra")).isTrue();
	}

	private boolean tableExists(String table) throws SQLException {
		try (Connection connection = dataSource.getConnection();
				var statement = connection
						.prepareStatement("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?")) {
			statement.setString(1, table);
			try (var resultSet = statement.executeQuery()) {
				return resultSet.next();
			}
		}
	}
}
