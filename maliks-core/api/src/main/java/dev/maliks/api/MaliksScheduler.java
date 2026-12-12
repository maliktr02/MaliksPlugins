package dev.maliks.api;

import java.util.concurrent.TimeUnit;

/**
 * Paper ve Folia üzerinde aynı şekilde çalışan zamanlayıcı.
 *
 * <p>
 * Paper'da bölge zamanlayıcıları ana iş parçacığına delege edilir; Folia'da
 * gerçek bölge zamanlayıcıları kullanılır. Modüller bu arayüzü kullandığı
 * sürece iki platformda da çalışır.
 */
public interface MaliksScheduler {

	/** Ana iş parçacığında hemen çalıştırır. */
	MaliksTask runSync(Runnable task);

	/** Ana iş parçacığında gecikmeli çalıştırır (tick). */
	MaliksTask runSyncLater(Runnable task, long delayTicks);

	/** Ana iş parçacığında periyodik çalıştırır (tick). */
	MaliksTask runSyncTimer(Runnable task, long delayTicks, long periodTicks);

	/** Asenkron havuzda hemen çalıştırır. */
	MaliksTask runAsync(Runnable task);

	/** Asenkron havuzda gecikmeli çalıştırır. */
	MaliksTask runAsyncLater(Runnable task, long delay, TimeUnit unit);

	/** Asenkron havuzda periyodik çalıştırır. */
	MaliksTask runAsyncTimer(Runnable task, long delay, long period, TimeUnit unit);

	/** Sunucu Folia mı? */
	boolean isFolia();

	/** İptal edilebilir görev tutamacı. */
	interface MaliksTask {

		/** Görevi iptal eder. Birden fazla çağrı güvenlidir. */
		void cancel();

		boolean isCancelled();
	}
}
