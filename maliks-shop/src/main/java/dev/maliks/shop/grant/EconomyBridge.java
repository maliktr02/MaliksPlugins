package dev.maliks.shop.grant;

import java.math.BigDecimal;
import java.util.UUID;

/** Minimal money abstraction so the shop works with or without Vault. */
public interface EconomyBridge {

	boolean available();

	BigDecimal balance(UUID player);

	boolean deposit(UUID player, BigDecimal amount);

	boolean withdraw(UUID player, BigDecimal amount);
}
