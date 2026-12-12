package dev.maliks.eco.economy;

import java.math.BigDecimal;
import java.util.UUID;

/** Bir hesabın işlem öncesi ve sonrası bakiyesi. */
record BalanceChange(UUID uuid, String currency, BigDecimal before, BigDecimal after) {
}
