package dev.maliks.eco.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Ekonomi servisi. Tüm metotlar asenkron çalışır; ana sunucu iş parçacığı
 * bloklanmaz.
 *
 * <p>
 * Para birimi desteklenen tüm işlemlerde açıkça belirtilir, böylece ileride
 * çoklu para birimi eklenmesi mevcut veriyi bozmaz.
 */
public interface EconomyService {

	/** Varsayılan para birimi anahtarı. */
	String defaultCurrency();

	/** Hesabın bakiyesi. Hesap yoksa sıfır döner. */
	CompletableFuture<BigDecimal> balance(UUID uuid, String currency);

	default CompletableFuture<BigDecimal> balance(UUID uuid) {
		return balance(uuid, defaultCurrency());
	}

	/** Hesap yeterli bakiyeye sahip mi? */
	CompletableFuture<Boolean> has(UUID uuid, String currency, BigDecimal amount);

	/** Hesap kaydı var mı? (Bakiye sıfır olsa bile {@code true} döner.) */
	CompletableFuture<Boolean> accountExists(UUID uuid, String currency);

	/** Hesap yoksa başlangıç bakiyesiyle oluşturur. */
	CompletableFuture<Void> ensureAccount(UUID uuid, String currency);

	/** Bakiyeyi kesin değere ayarlar (yönetici işlemi). */
	CompletableFuture<TransactionResult> set(UUID uuid, String currency, BigDecimal amount, String reason);

	/** Bakiye ekler. */
	CompletableFuture<TransactionResult> deposit(UUID uuid, String currency, BigDecimal amount, String reason);

	/**
	 * Bakiye düşer. Yetersiz bakiye {@link FailureReason#INSUFFICIENT_FUNDS} ile
	 * döner.
	 */
	CompletableFuture<TransactionResult> withdraw(UUID uuid, String currency, BigDecimal amount, String reason);

	/**
	 * Oyuncular arası transfer.
	 *
	 * @param idempotencyKey
	 *            aynı anahtar tekrar gönderilirse işlem bir kez uygulanır
	 */
	CompletableFuture<TransactionResult> transfer(UUID from, UUID to, String currency, BigDecimal amount, UUID actor,
			String idempotencyKey);

	/** En yüksek bakiyeli hesaplar. */
	CompletableFuture<List<BalanceEntry>> top(String currency, int limit);

	/** İşlem geçmişi. */
	CompletableFuture<List<TransactionRecord>> history(UUID uuid, String currency, int limit);

	/** Bir bakiye kaydı. */
	record BalanceEntry(UUID uuid, BigDecimal balance) {
	}

	/** Bir işlem kaydı. */
	record TransactionRecord(long id, UUID uuid, BigDecimal amount, BigDecimal balanceAfter, String type,
			String reference, long createdAt) {
	}
}
