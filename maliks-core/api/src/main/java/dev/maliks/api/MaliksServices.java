package dev.maliks.api;

import java.util.Optional;

/**
 * Modüllerin birbirine doğrudan bağımlı olmadan servis paylaşmasını sağlar.
 *
 * <p>
 * Servisler sınıf anahtarıyla kaydedilir. Bir modül yoksa {@link #find(Class)}
 * boş döner; bu sayede isteğe bağlı entegrasyonlar güvenle kontrol edilebilir.
 */
public interface MaliksServices {

	/**
	 * Bir servisi kaydeder. Aynı tipte kayıt varsa üzerine yazılır.
	 *
	 * @throws IllegalArgumentException
	 *             servis {@code null} ise
	 */
	<T> void register(Class<T> type, T service);

	/** Kaydı kaldırır. Kayıt yoksa sessizce döner. */
	<T> void unregister(Class<T> type);

	<T> Optional<T> find(Class<T> type);

	/**
	 * Servisi döndürür, yoksa {@link IllegalStateException} fırlatır.
	 *
	 * <p>
	 * Yalnızca servisin varlığı garanti edilen yerlerde kullanılmalıdır.
	 */
	default <T> T require(Class<T> type) {
		return find(type)
				.orElseThrow(() -> new IllegalStateException("Gerekli servis kayıtlı değil: " + type.getName()));
	}

	boolean isRegistered(Class<?> type);
}
