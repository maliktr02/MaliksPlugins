package dev.maliks.rewards.grant;

import java.math.BigDecimal;
import java.util.UUID;

/** Fallback used when no Vault economy provider is installed. */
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
}
