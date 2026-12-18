package dev.maliks.jobs.economy;

import java.math.BigDecimal;
import java.util.UUID;

/** Minimal money abstraction so jobs work with or without Vault. */
public interface EconomyBridge {

	boolean available();

	BigDecimal balance(UUID player);

	boolean deposit(UUID player, BigDecimal amount);
}
