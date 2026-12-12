package dev.maliks.api;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Asenkron veritabanı erişimi.
 *
 * <p>
 * Tüm sorgular ayrı bir iş parçacığı havuzunda çalışır; ana sunucu iş parçacığı
 * asla bloklanmaz. Dönen {@link CompletableFuture} değerleri ana iş
 * parçacığından okunabilir.
 *
 * <p>
 * SQLite, MySQL/MariaDB ve PostgreSQL desteklenir. Modül SQL'leri yazarken
 * aktif lehçeyi {@link #dialect()} ile kontrol edebilir.
 */
public interface MaliksStorage {

	/** Etkilenen satır sayısını döndürür. */
	CompletableFuture<Integer> update(String sql, Object... params);

	/**
	 * Oluşturulan satırın otomatik anahtarını döndürür; desteklenmiyorsa
	 * {@code -1}.
	 */
	CompletableFuture<Long> insert(String sql, Object... params);

	<T> CompletableFuture<List<T>> query(String sql, RowMapper<T> mapper, Object... params);

	<T> CompletableFuture<Optional<T>> queryFirst(String sql, RowMapper<T> mapper, Object... params);

	/**
	 * Tek bir veritabanı işleminde (transaction) çalıştırır.
	 *
	 * <p>
	 * İş blok içinde istisna fırlatırsa tüm değişiklikler geri alınır.
	 */
	<T> CompletableFuture<T> transaction(SqlTransaction<T> work);

	/** Bağlantı sağlıklı mı? */
	boolean isHealthy();

	/**
	 * Modüle ait şema göçlerini uygular. Sunucu açılışında, modül etkinleşmeden
	 * önce senkron olarak çağrılmalıdır.
	 *
	 * @param module
	 *            göçleri izleyen modül adı, örn. {@code eco}
	 * @param resourceLoader
	 *            göç dosyalarını çözecek sınıf yükleyici
	 * @param migrations
	 *            sıralanacak göç listesi
	 * @return bu çağrıda uygulanan göç sayısı
	 */
	int applyMigrations(String module, ClassLoader resourceLoader, java.util.List<Migration> migrations);

	/** Aktif lehçe: {@code sqlite}, {@code mysql} veya {@code postgres}. */
	String dialect();

	/** Sonuç kümesinden nesne üretir. */
	@FunctionalInterface
	interface RowMapper<T> {
		T map(java.sql.ResultSet resultSet) throws java.sql.SQLException;
	}

	/** Bir transaction içinde kullanılabilen senkron yürütücü. */
	interface SqlExecutor {

		int update(String sql, Object... params) throws java.sql.SQLException;

		long insert(String sql, Object... params) throws java.sql.SQLException;

		<T> List<T> query(String sql, RowMapper<T> mapper, Object... params) throws java.sql.SQLException;

		<T> Optional<T> queryFirst(String sql, RowMapper<T> mapper, Object... params) throws java.sql.SQLException;
	}

	/** Transaction gövdesi. */
	@FunctionalInterface
	interface SqlTransaction<T> {
		T execute(SqlExecutor executor) throws java.sql.SQLException;
	}
}
