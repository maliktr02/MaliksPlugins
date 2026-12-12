package dev.maliks.core.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcStorageTest {

	@TempDir
	Path tempDir;

	private DataSource dataSource;
	private JdbcStorage storage;

	@BeforeEach
	void setUp() throws SQLException {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("test.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 2);
		try (Connection connection = dataSource.getConnection(); var statement = connection.createStatement()) {
			statement.executeUpdate("CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid VARCHAR(36),"
					+ " balance DECIMAL(19, 2), kind VARCHAR(16))");
		}
	}

	@AfterEach
	void tearDown() {
		storage.close();
		((com.zaxxer.hikari.HikariDataSource) dataSource).close();
	}

	@Test
	void insertsAndReadsBack() {
		UUID uuid = UUID.randomUUID();

		long id = storage.insert("INSERT INTO accounts (uuid, balance) VALUES (?, ?)", uuid, 10).join();
		List<UUID> ids = storage
				.query("SELECT uuid FROM accounts", resultSet -> UUID.fromString(resultSet.getString(1))).join();

		assertThat(id).isPositive();
		assertThat(ids).containsExactly(uuid);
	}

	@Test
	void uuidAndEnumParametersAreBound() {
		UUID uuid = UUID.randomUUID();
		storage.update("INSERT INTO accounts (uuid, kind) VALUES (?, ?)", uuid, Kind.PREMIUM).join();

		String storedKind = storage.queryFirst("SELECT kind FROM accounts", resultSet -> resultSet.getString(1)).join()
				.orElseThrow();
		assertThat(storedKind).isEqualTo("PREMIUM");
	}

	@Test
	void transactionRollsBackOnFailure() {
		UUID uuid = UUID.randomUUID();
		storage.update("INSERT INTO accounts (uuid, balance) VALUES (?, ?)", uuid, 5).join();

		assertThatThrownBy(() -> storage.transaction(transaction -> {
			transaction.update("UPDATE accounts SET balance = 100 WHERE uuid = ?", uuid);
			throw new IllegalStateException("test");
		}).join()).isInstanceOf(CompletionException.class);

		assertThat(currentBalance(uuid)).isEqualTo(5);
	}

	@Test
	void transactionCommitsOnSuccess() {
		UUID uuid = UUID.randomUUID();
		storage.update("INSERT INTO accounts (uuid, balance) VALUES (?, ?)", uuid, 5).join();

		storage.transaction(transaction -> {
			transaction.update("UPDATE accounts SET balance = 42 WHERE uuid = ?", uuid);
			return null;
		}).join();

		assertThat(currentBalance(uuid)).isEqualTo(42);
	}

	@Test
	void reportsHealthAndDialect() {
		assertThat(storage.dialect()).isEqualTo("sqlite");
		assertThat(storage.isHealthy()).isTrue();
	}

	private int currentBalance(UUID uuid) {
		return storage.queryFirst("SELECT balance FROM accounts WHERE uuid = ?", resultSet -> resultSet.getInt(1), uuid)
				.join().orElseThrow();
	}

	private enum Kind {
		BASIC, PREMIUM
	}
}
