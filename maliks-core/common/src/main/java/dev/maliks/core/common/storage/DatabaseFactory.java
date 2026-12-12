package dev.maliks.core.common.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/** Creates a HikariCP connection pool from {@link DatabaseSettings} values. */
public final class DatabaseFactory {

	private DatabaseFactory() {
	}

	public static HikariDataSource create(DatabaseSettings settings) {
		HikariConfig config = new HikariConfig();
		config.setPoolName("Maliks-" + settings.type().name().toLowerCase(java.util.Locale.ROOT));
		config.setConnectionTimeout(10_000L);
		config.setValidationTimeout(5_000L);
		config.setDriverClassName(driverClass(settings.type()));
		config.setJdbcUrl(jdbcUrl(settings));
		config.setMaximumPoolSize(Math.max(1, settings.poolSize()));
		config.setMinimumIdle(1);
		config.setAutoCommit(true);

		if (settings.type() == DatabaseSettings.Type.SQLITE) {
			config.setMaxLifetime(0L);
			config.setIdleTimeout(0L);
		} else {
			config.setUsername(settings.username());
			config.setPassword(settings.password());
			config.setMaxLifetime(1_800_000L);
			config.setKeepaliveTime(300_000L);
			if (settings.type() == DatabaseSettings.Type.MYSQL) {
				config.addDataSourceProperty("cachePrepStmts", "true");
				config.addDataSourceProperty("prepStmtCacheSize", "250");
				config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
				config.addDataSourceProperty("useServerPrepStmts", "true");
			}
		}

		return new HikariDataSource(config);
	}

	private static String driverClass(DatabaseSettings.Type type) {
		return switch (type) {
			case SQLITE -> "org.sqlite.JDBC";
			case MYSQL -> "org.mariadb.jdbc.Driver";
			case POSTGRES -> "org.postgresql.Driver";
		};
	}

	private static String jdbcUrl(DatabaseSettings settings) {
		return switch (settings.type()) {
			case SQLITE -> "jdbc:sqlite:" + settings.file().toAbsolutePath();
			case MYSQL -> "jdbc:mariadb://%s:%d/%s?useUnicode=true&characterEncoding=utf8".formatted(settings.host(),
					settings.port(), settings.database());
			case POSTGRES ->
				"jdbc:postgresql://%s:%d/%s".formatted(settings.host(), settings.port(), settings.database());
		};
	}
}
