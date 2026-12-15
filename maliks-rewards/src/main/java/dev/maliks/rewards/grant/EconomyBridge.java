package dev.maliks.rewards.grant;

import java.math.BigDecimal;
import java.util.UUID;

/** Minimal money abstraction so rewards work with or without Vault. */
public interface EconomyBridge {

	boolean available();

	BigDecimal balance(UUID player);

	boolean deposit(UUID player, BigDecimal amount);
}
