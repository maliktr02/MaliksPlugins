package dev.maliks.auction.economy;

import java.math.BigDecimal;
import java.util.UUID;

/** Minimal money abstraction so the market works with or without Vault. */
public interface EconomyBridge {

	boolean available();

	boolean deposit(UUID player, BigDecimal amount);

	boolean withdraw(UUID player, BigDecimal amount);

	String format(BigDecimal amount);
}
