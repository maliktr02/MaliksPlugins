package dev.maliks.core.common.storage;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

/**
 * Database connection settings. Independent of Paper; can be created directly
 * in unit tests.
 *
 * @param type
 *            supported database type
 * @param host
 *            server address (unused for SQLite)
 * @param port
 *            connection port (unused for SQLite)
 * @param database
 *            database name
 * @param username
 *            username (unused for SQLite)
 * @param password
 *            password (unused for SQLite)
 * @param poolSize
 *            connection pool size
 * @param file
 *            path to the SQLite file
 */
public record DatabaseSettings(Type type, String host, int port, String database, String username, String password,
		int poolSize, Path file) {

	public DatabaseSettings {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(database, "database");
	}

	public static DatabaseSettings sqlite(Path file) {
		return new DatabaseSettings(Type.SQLITE, "localhost", 0, "maliks", "", "", 1, file);
	}

	public static DatabaseSettings mysql(String host, int port, String database, String username, String password) {
		return new DatabaseSettings(Type.MYSQL, host, port, database, username, password, 10, null);
	}

	public static DatabaseSettings postgres(String host, int port, String database, String username, String password) {
		return new DatabaseSettings(Type.POSTGRES, host, port, database, username, password, 10, null);
	}

	/** Dialect name used in module SQL. */
	public String dialect() {
		return type.dialect;
	}

	public enum Type {
		SQLITE("sqlite", 0), MYSQL("mysql", 3306), POSTGRES("postgres", 5432);

		private final String dialect;
		private final int defaultPort;

		Type(String dialect, int defaultPort) {
			this.dialect = dialect;
			this.defaultPort = defaultPort;
		}

		public int defaultPort() {
			return defaultPort;
		}

		public static Type parse(String raw) {
			if (raw == null) {
				return SQLITE;
			}
			return switch (raw.trim().toLowerCase(Locale.ROOT)) {
				case "mysql", "mariadb" -> MYSQL;
				case "postgres", "postgresql" -> POSTGRES;
				default -> SQLITE;
			};
		}
	}
}
