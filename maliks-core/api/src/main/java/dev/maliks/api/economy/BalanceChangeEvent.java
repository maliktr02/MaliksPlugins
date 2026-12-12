package dev.maliks.api.economy;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Bir hesabın bakiyesi değiştiğinde yayınlanan olay.
 *
 * @param uuid
 *            etkilenen oyuncu
 * @param currency
 *            para birimi anahtarı
 * @param oldBalance
 *            önceki bakiye
 * @param newBalance
 *            sonraki bakiye
 * @param reason
 *            değişikliğin nedeni, örn. {@code pay}, {@code admin-give}
 * @param actor
 *            işlemi yapan oyuncu; sistem işlemlerinde {@code null}
 */
public record BalanceChangeEvent(UUID uuid, String currency, BigDecimal oldBalance, BigDecimal newBalance,
		String reason, UUID actor) {

	public BalanceChangeEvent {
		Objects.requireNonNull(uuid, "uuid");
		Objects.requireNonNull(currency, "currency");
		Objects.requireNonNull(oldBalance, "oldBalance");
		Objects.requireNonNull(newBalance, "newBalance");
		Objects.requireNonNull(reason, "reason");
	}

	/** Bakiye değişim miktarı (pozitif veya negatif). */
	public BigDecimal delta() {
		return newBalance.subtract(oldBalance);
	}
}
