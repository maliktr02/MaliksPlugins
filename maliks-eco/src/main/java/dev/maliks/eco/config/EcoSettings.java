package dev.maliks.eco.config;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * MaliksEco configuration.
 *
 * @param currency
 *            default currency key
 * @param displayName
 *            currency name shown in messages (singular)
 * @param displayNamePlural
 *            currency name shown in messages (plural)
 * @param startingBalance
 *            balance granted to a player on first join
 * @param maxBalance
 *            upper limit an account may reach
 * @param minTransfer
 *            smallest amount accepted by a transfer
 * @param transferTax
 *            percentage tax taken from a transfer (0–100)
 * @param baltopSize
 *            number of players shown by {@code /baltop}
 */
public record EcoSettings(String currency, String displayName, String displayNamePlural,
		java.math.BigDecimal startingBalance, java.math.BigDecimal maxBalance, java.math.BigDecimal minTransfer,
		double transferTax, int baltopSize) {

	public static EcoSettings load(FileConfiguration config) {
		return new EcoSettings(config.getString("currency.key", "money"), config.getString("currency.name", "credit"),
				config.getString("currency.name-plural", "credits"),
				new java.math.BigDecimal(config.getString("economy.starting-balance", "100")),
				new java.math.BigDecimal(config.getString("economy.max-balance", "1000000000")),
				new java.math.BigDecimal(config.getString("economy.min-transfer", "1")),
				Math.max(0, Math.min(100, config.getDouble("economy.transfer-tax", 0))),
				Math.max(1, Math.min(100, config.getInt("economy.baltop-size", 10))));
	}
}
