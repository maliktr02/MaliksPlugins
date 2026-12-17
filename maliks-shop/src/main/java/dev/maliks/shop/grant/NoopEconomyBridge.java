package dev.maliks.shop.grant;

import java.math.BigDecimal;
import java.util.UUID;

/** Economy bridge used when no Vault provider exists; every transfer fails. */
public final class NoopEconomyBridge implements EconomyBridge {

	@Override
	public boolean available() {
		return false;
	}

	@Override
	public BigDecimal balance(UUID player) {
		return BigDecimal.ZERO;
	}

	@Override
	public boolean deposit(UUID player, BigDecimal amount) {
		return false;
	}

	@Override
	public boolean withdraw(UUID player, BigDecimal amount) {
		return false;
	}
}
