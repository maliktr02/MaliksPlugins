package dev.maliks.api;

/**
 * MaliksPlugins ekosisteminin çalışan sunucudaki giriş noktası.
 *
 * <p>
 * Herhangi bir modül, Bukkit servis kayıt defteri üzerinden bu arayüze ulaşır:
 *
 * <pre>{@code
 * MaliksAPI api = Bukkit.getServicesManager().load(MaliksAPI.class);
 * }</pre>
 */
public interface MaliksAPI {

	/** Ekosistem sürümü, örn. {@code 1.0.0}. */
	String version();

	/** Modüller arası servis paylaşımı. */
	MaliksServices services();

	/** Tip güvenli, asenkron olay yolu. */
	MaliksEvents events();

	/** Paper ve Folia üzerinde çalışan zamanlayıcı soyutlaması. */
	MaliksScheduler scheduler();

	/** MiniMessage tabanlı, yerelleştirilebilir mesaj servisi. */
	MaliksMessages messages();

	/** Asenkron veritabanı erişimi. */
	MaliksStorage storage();
}
