package dev.maliks.core.common.migration;

import dev.maliks.api.Migration;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Modül başına sürümlenmiş şema göçlerini uygular.
 *
 * <p>
 * Uygulanan göçler {@code maliks_schema_migrations} tablosunda tutulur; aynı
 * göç iki kez çalıştırılmaz. Göçler sunucu açılışında senkron olarak, modül
 * etkinleşmeden önce uygulanır.
 */
public final class MigrationRunner {

	private static final String TRACKING_TABLE = """
			CREATE TABLE IF NOT EXISTS maliks_schema_migrations (
			    module     VARCHAR(64) NOT NULL,
			    version    INT         NOT NULL,
			    applied_at BIGINT      NOT NULL,
			    PRIMARY KEY (module, version)
			)
			""";

	private final DataSource dataSource;
	private final Logger logger;

	public MigrationRunner(DataSource dataSource, Logger logger) {
		this.dataSource = dataSource;
		this.logger = logger;
	}

	/**
	 * Verilen göçleri uygular.
	 *
	 * @return bu çağrıda uygulanan göç sayısı
	 */
	public int run(String module, ClassLoader resourceLoader, List<Migration> migrations) {
		List<Migration> ordered = new ArrayList<>(migrations);
		ordered.sort(Comparator.comparingInt(Migration::version));

		try (Connection connection = dataSource.getConnection()) {
			try (Statement statement = connection.createStatement()) {
				statement.executeUpdate(TRACKING_TABLE);
			}

			Set<Integer> applied = appliedVersions(connection, module);
			int appliedNow = 0;

			for (Migration migration : ordered) {
				if (applied.contains(migration.version())) {
					continue;
				}
				apply(connection, module, resourceLoader, migration);
				appliedNow++;
			}

			if (appliedNow > 0) {
				int appliedCount = appliedNow;
				logger.info(() -> "'" + module + "' modülü için " + appliedCount + " şema göçü uygulandı.");
			}
			return appliedNow;
		} catch (SQLException exception) {
			throw new IllegalStateException("'" + module + "' modülü şema göçleri uygulanamadı", exception);
		}
	}

	private void apply(Connection connection, String module, ClassLoader loader, Migration migration)
			throws SQLException {
		String script = read(loader, migration.resource());
		List<String> statements = SqlSplitter.split(script);
		if (statements.isEmpty()) {
			logger.warning(() -> "Boş göç dosyası atlandı: " + migration.resource());
		}

		boolean previousAutoCommit = connection.getAutoCommit();
		connection.setAutoCommit(false);
		try {
			try (Statement statement = connection.createStatement()) {
				for (String sql : statements) {
					try {
						statement.execute(sql);
					} catch (SQLException exception) {
						throw new SQLException(
								"Göç " + migration.version() + " (" + migration.resource() + ") başarısız: " + sql,
								exception);
					}
				}
			}

			try (PreparedStatement marker = connection.prepareStatement(
					"INSERT INTO maliks_schema_migrations (module, version, applied_at) VALUES (?, ?, ?)")) {
				marker.setString(1, module);
				marker.setInt(2, migration.version());
				marker.setLong(3, System.currentTimeMillis());
				marker.executeUpdate();
			}

			connection.commit();
			logger.info(() -> "'" + module + "' modülü göçü uygulandı: V" + migration.version());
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

	private Set<Integer> appliedVersions(Connection connection, String module) throws SQLException {
		Set<Integer> versions = new HashSet<>();
		try (PreparedStatement statement = connection
				.prepareStatement("SELECT version FROM maliks_schema_migrations WHERE module = ?")) {
			statement.setString(1, module);
			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					versions.add(resultSet.getInt(1));
				}
			}
		}
		return versions;
	}

	private String read(ClassLoader loader, String resource) {
		try (InputStream stream = loader.getResourceAsStream(resource)) {
			if (stream == null) {
				throw new IllegalStateException("Göç dosyası bulunamadı: " + resource);
			}
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException exception) {
			logger.log(Level.SEVERE, "Göç dosyası okunamadı: " + resource, exception);
			throw new IllegalStateException("Göç dosyası okunamadı: " + resource, exception);
		}
	}
}
