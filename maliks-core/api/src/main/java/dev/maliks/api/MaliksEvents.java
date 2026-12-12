package dev.maliks.api;

import java.util.function.Consumer;

/**
 * Modüller arası tip güvenli olay yolu.
 *
 * <p>
 * Olaylar varsayılan olarak asenkron teslim edilir; bu sayede ana sunucu iş
 * parçacığı (main thread) yorulmaz. Ana iş parçacığında çalışması zorunlu işler
 * dinleyici tarafında {@link MaliksScheduler#runSync(Runnable)} ile
 * planlanmalıdır.
 */
public interface MaliksEvents {

	/** Olayı yayınlar. Hiçbir dinleyici yoksa sessizce döner. */
	void publish(Object event);

	/**
	 * Belirtilen tip (ve alt tipleri) için dinleyici kaydeder.
	 *
	 * @return kaydı iptal etmek için kullanılan abonelik
	 */
	<T> Subscription subscribe(Class<T> type, Consumer<T> handler);

	/** Aboneliği sonlandırır. Birden fazla çağrı güvenlidir. */
	interface Subscription extends AutoCloseable {
		@Override
		void close();
	}
}
