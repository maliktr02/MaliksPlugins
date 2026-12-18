package dev.maliks.mail.economy;

import java.math.BigDecimal;
import java.util.UUID;

/** Minimal money abstraction so mail works with or without Vault. */
public interface EconomyBridge {

	boolean available();

	BigDecimal balance(UUID player);

	boolean deposit(UUID player, BigDecimal amount);

	boolean withdraw(UUID player, BigDecimal amount);

	String format(BigDecimal amount);
}
