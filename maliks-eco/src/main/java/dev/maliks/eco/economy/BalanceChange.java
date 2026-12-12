package dev.maliks.eco.economy;

import java.math.BigDecimal;
import java.util.UUID;

/** Balance of an account before and after an operation. */
record BalanceChange(UUID uuid, String currency, BigDecimal before, BigDecimal after) {
}
