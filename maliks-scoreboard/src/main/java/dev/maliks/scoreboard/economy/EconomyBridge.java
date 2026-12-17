package dev.maliks.scoreboard.economy;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only view of the Vault economy, kept small on purpose: the sidebar only
 * ever asks whether money exists and what a balance looks like.
 */
public interface EconomyBridge {

	/** True when a Vault economy provider is answering. */
	boolean available();

	/** The player's balance; zero without a provider. */
	BigDecimal balance(UUID player);

	/** The provider's own currency rendering of an amount. */
	String format(BigDecimal amount);

	/** The bridge to use when Vault or its economy is absent. */
	static EconomyBridge none() {
		return new EconomyBridge() {

			@Override
			public boolean available() {
				return false;
			}

			@Override
			public BigDecimal balance(UUID player) {
				return BigDecimal.ZERO;
			}

			@Override
			public String format(BigDecimal amount) {
				return "";
			}
		};
	}
}
