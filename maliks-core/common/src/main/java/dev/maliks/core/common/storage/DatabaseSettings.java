package dev.maliks.core.common.storage;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

/**
 * Veritabanı bağlantı ayarları. Paper'dan bağımsızdır; birim testlerinde
 * doğrudan oluşturulabilir.
 *
 * @param type
 *            desteklenen veritabanı türü
 * @param host
 *            sunucu adresi (SQLite için kullanılmaz)
 * @param port
 *            bağlantı noktası (SQLite için kullanılmaz)
 * @param database
 *            veritabanı adı
 * @param username
 *            kullanıcı adı (SQLite için kullanılmaz)
 * @param password
 *            parola (SQLite için kullanılmaz)
 * @param poolSize
 *            bağlantı havuzu boyutu
 * @param file
 *            SQLite dosyasının yolu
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

	/** Modül SQL'lerinde kullanılan lehçe adı. */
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
