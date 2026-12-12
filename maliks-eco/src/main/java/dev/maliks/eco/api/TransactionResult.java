package dev.maliks.eco.api;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Ekonomi işlemlerinin sonucu.
 *
 * @param success
 *            işlem uygulandı mı
 * @param balance
 *            işlem sonrası bakiye (başarısızlıkta mevcut bakiye)
 * @param reason
 *            başarısızlık nedeni; başarılı işlemlerde {@code null}
 */
public record TransactionResult(boolean success, BigDecimal balance, FailureReason reason) {

	public TransactionResult {
		Objects.requireNonNull(balance, "balance");
	}

	public static TransactionResult success(BigDecimal balance) {
		return new TransactionResult(true, balance, null);
	}

	public static TransactionResult failure(FailureReason reason, BigDecimal balance) {
		return new TransactionResult(false, balance, reason);
	}
}
