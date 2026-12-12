package dev.maliks.core.common.storage;

import dev.maliks.api.Migration;
import dev.maliks.api.MaliksStorage;
import dev.maliks.core.common.migration.MigrationRunner;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * JDBC üzerinden çalışan {@link MaliksStorage} uygulaması.
 *
 * <p>
 * Paper'dan bağımsızdır; yalnızca bir {@link DataSource} ister. Bu sayede birim
 * testlerinde SQLite ile doğrudan doğrulanabilir.
 */
public final class JdbcStorage implements MaliksStorage, AutoCloseable {

	private final DataSource dataSource;
	private final ExecutorService executor;
	private final String dialect;
	private volatile boolean closed;

	public JdbcStorage(DataSource dataSource, String dialect, int threads) {
		this.dataSource = dataSource;
		this.dialect = dialect;
		this.executor = Executors.newFixedThreadPool(Math.max(1, threads), new WorkerThreadFactory());
	}

	@Override
	public CompletableFuture<Integer> update(String sql, Object... params) {
		return supply(() -> {
			try (Connection connection = dataSource.getConnection();
					PreparedStatement statement = connection.prepareStatement(sql)) {
				bind(statement, params);
				return statement.executeUpdate();
			}
		});
	}

	@Override
	public CompletableFuture<Long> insert(String sql, Object... params) {
		return supply(() -> {
			try (Connection connection = dataSource.getConnection();
					PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				bind(statement, params);
				statement.executeUpdate();
				try (ResultSet keys = statement.getGeneratedKeys()) {
					return keys.next() ? keys.getLong(1) : -1L;
				}
			}
		});
	}

	@Override
	public <T> CompletableFuture<List<T>> query(String sql, RowMapper<T> mapper, Object... params) {
		return supply(() -> {
			try (Connection connection = dataSource.getConnection();
					PreparedStatement statement = connection.prepareStatement(sql)) {
				bind(statement, params);
				try (ResultSet resultSet = statement.executeQuery()) {
					List<T> results = new ArrayList<>();
					while (resultSet.next()) {
						results.add(mapper.map(resultSet));
					}
					return results;
				}
			}
		});
	}

	@Override
	public <T> CompletableFuture<Optional<T>> queryFirst(String sql, RowMapper<T> mapper, Object... params) {
		return query(sql, mapper, params)
				.thenApply(list -> list.isEmpty() ? Optional.empty() : Optional.of(list.get(0)));
	}

	@Override
	public <T> CompletableFuture<T> transaction(SqlTransaction<T> work) {
		return supply(() -> {
			try (Connection connection = dataSource.getConnection()) {
				boolean previousAutoCommit = connection.getAutoCommit();
				connection.setAutoCommit(false);
				try {
					T result = work.execute(new Executor(connection));
					connection.commit();
					return result;
				} catch (SQLException | RuntimeException failure) {
					try {
						connection.rollback();
					} catch (SQLException rollbackFailure) {
						failure.addSuppressed(rollbackFailure);
					}
					throw failure;
				} finally {
					try {
						connection.setAutoCommit(previousAutoCommit);
					} catch (SQLException ignored) {
						// bağlantı kapanıyorsa yok sayılabilir
					}
				}
			}
		});
	}

	@Override
	public boolean isHealthy() {
		if (closed) {
			return false;
		}
		try (Connection connection = dataSource.getConnection()) {
			return connection.isValid(2);
		} catch (SQLException exception) {
			return false;
		}
	}

	@Override
	public int applyMigrations(String module, ClassLoader resourceLoader, List<Migration> migrations) {
		return new MigrationRunner(dataSource, Logger.getLogger("MaliksCore")).run(module, resourceLoader, migrations);
	}

	@Override
	public String dialect() {
		return dialect;
	}

	@Override
	public void close() {
		closed = true;
		executor.shutdown();
	}

	private <T> CompletableFuture<T> supply(SqlCallable<T> callable) {
		if (closed) {
			return CompletableFuture.failedFuture(new IllegalStateException("Veritabanı bağlantısı kapalı"));
		}
		return CompletableFuture.supplyAsync(() -> {
			try {
				return callable.call();
			} catch (SQLException exception) {
				throw new CompletionException(exception);
			}
		}, executor);
	}

	static void bind(PreparedStatement statement, Object[] params) throws SQLException {
		if (params == null) {
			return;
		}
		for (int index = 0; index < params.length; index++) {
			Object param = params[index];
			if (param == null) {
				statement.setObject(index + 1, null);
			} else if (param instanceof UUID uuid) {
				statement.setString(index + 1, uuid.toString());
			} else if (param instanceof Enum<?> enumValue) {
				statement.setString(index + 1, enumValue.name());
			} else {
				statement.setObject(index + 1, param);
			}
		}
	}

	@FunctionalInterface
	private interface SqlCallable<T> {
		T call() throws SQLException;
	}

	private static final class Executor implements SqlExecutor {

		private final Connection connection;

		private Executor(Connection connection) {
			this.connection = connection;
		}

		@Override
		public int update(String sql, Object... params) throws SQLException {
			try (PreparedStatement statement = connection.prepareStatement(sql)) {
				bind(statement, params);
				return statement.executeUpdate();
			}
		}

		@Override
		public long insert(String sql, Object... params) throws SQLException {
			try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				bind(statement, params);
				statement.executeUpdate();
				try (ResultSet keys = statement.getGeneratedKeys()) {
					return keys.next() ? keys.getLong(1) : -1L;
				}
			}
		}

		@Override
		public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) throws SQLException {
			try (PreparedStatement statement = connection.prepareStatement(sql)) {
				bind(statement, params);
				try (ResultSet resultSet = statement.executeQuery()) {
					List<T> results = new ArrayList<>();
					while (resultSet.next()) {
						results.add(mapper.map(resultSet));
					}
					return results;
				}
			}
		}

		@Override
		public <T> Optional<T> queryFirst(String sql, RowMapper<T> mapper, Object... params) throws SQLException {
			List<T> results = query(sql, mapper, params);
			return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
		}
	}

	private static final class WorkerThreadFactory implements ThreadFactory {

		private final AtomicInteger counter = new AtomicInteger();

		@Override
		public Thread newThread(Runnable runnable) {
			Thread thread = new Thread(runnable, "Maliks-Storage-" + counter.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		}
	}
}
