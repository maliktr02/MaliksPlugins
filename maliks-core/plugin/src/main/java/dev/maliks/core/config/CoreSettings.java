package dev.maliks.core.config;

import dev.maliks.core.common.storage.DatabaseSettings;
import java.nio.file.Path;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Type-safe view over the MaliksCore configuration.
 *
 * @param storage
 *            database settings
 * @param locale
 *            default message locale, e.g. {@code en_us}
 * @param playerLocale
 *            use each player's client locale
 * @param debug
 *            verbose logging
 */
public record CoreSettings(StorageConfig storage, String locale, boolean playerLocale, boolean debug) {

	public static CoreSettings load(FileConfiguration config) {
		StorageConfig storage = new StorageConfig(config.getString("storage.type", "sqlite"),
				config.getString("storage.host", "localhost"), config.getInt("storage.port", 0),
				config.getString("storage.database", "maliks"), config.getString("storage.username", "root"),
				config.getString("storage.password", ""), Math.max(1, config.getInt("storage.pool-size", 10)),
				config.getString("storage.sqlite-file", "data.db"));
		return new CoreSettings(storage, config.getString("messages.locale", "en_us"),
				config.getBoolean("messages.player-locale", true), config.getBoolean("debug", false));
	}

	public record StorageConfig(String typeName, String host, int port, String database, String username,
			String password, int poolSize, String sqliteFile) {

		public DatabaseSettings toDatabaseSettings(Path dataFolder) {
			DatabaseSettings.Type type = DatabaseSettings.Type.parse(typeName);
			if (type == DatabaseSettings.Type.SQLITE) {
				return DatabaseSettings.sqlite(dataFolder.resolve(sqliteFile));
			}
			int resolvedPort = port > 0 ? port : type.defaultPort();
			return new DatabaseSettings(type, host, resolvedPort, database, username, password, Math.max(2, poolSize),
					null);
		}
	}
}
