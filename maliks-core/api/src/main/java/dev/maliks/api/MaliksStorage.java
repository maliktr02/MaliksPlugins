package dev.maliks.api;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Asynchronous database access.
 *
 * <p>
 * All queries run on a separate thread pool; the main server thread is never
 * blocked. The returned {@link CompletableFuture} values can be read from the
 * main thread.
 *
 * <p>
 * SQLite, MySQL/MariaDB and PostgreSQL are supported. When writing module SQL,
 * you can check the active dialect via {@link #dialect()}.
 */
public interface MaliksStorage {

	/** Returns the number of affected rows. */
	CompletableFuture<Integer> update(String sql, Object... params);

	/**
	 * Returns the auto-generated key of the inserted row; {@code -1} if it is not
	 * supported.
	 */
	CompletableFuture<Long> insert(String sql, Object... params);

	<T> CompletableFuture<List<T>> query(String sql, RowMapper<T> mapper, Object... params);

	<T> CompletableFuture<Optional<T>> queryFirst(String sql, RowMapper<T> mapper, Object... params);

	/**
	 * Runs within a single database transaction.
	 *
	 * <p>
	 * If the work block throws an exception, all changes are rolled back.
	 */
	<T> CompletableFuture<T> transaction(SqlTransaction<T> work);

	/** Is the connection healthy? */
	boolean isHealthy();

	/**
	 * Applies the module's schema migrations. Must be called synchronously during
	 * server startup, before the module is enabled.
	 *
	 * @param module
	 *            name of the module tracking the migrations, e.g. {@code eco}
	 * @param resourceLoader
	 *            class loader used to resolve migration files
	 * @param migrations
	 *            list of migrations to be sorted
	 * @return number of migrations applied in this call
	 */
	int applyMigrations(String module, ClassLoader resourceLoader, java.util.List<Migration> migrations);

	/** Active dialect: {@code sqlite}, {@code mysql} or {@code postgres}. */
	String dialect();

	/** Creates an object from a result set. */
	@FunctionalInterface
	interface RowMapper<T> {
		T map(java.sql.ResultSet resultSet) throws java.sql.SQLException;
	}

	/** Synchronous executor usable inside a transaction. */
	interface SqlExecutor {

		int update(String sql, Object... params) throws java.sql.SQLException;

		long insert(String sql, Object... params) throws java.sql.SQLException;

		<T> List<T> query(String sql, RowMapper<T> mapper, Object... params) throws java.sql.SQLException;

		<T> Optional<T> queryFirst(String sql, RowMapper<T> mapper, Object... params) throws java.sql.SQLException;
	}

	/** Transaction body. */
	@FunctionalInterface
	interface SqlTransaction<T> {
		T execute(SqlExecutor executor) throws java.sql.SQLException;
	}
}
