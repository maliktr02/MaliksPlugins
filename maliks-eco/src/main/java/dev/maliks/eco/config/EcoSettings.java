package dev.maliks.eco.config;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * MaliksEco yapılandırması.
 *
 * @param currency
 *            varsayılan para birimi anahtarı
 * @param displayName
 *            mesajlarda görünen para birimi adı (tekil)
 * @param displayNamePlural
 *            mesajlarda görünen para birimi adı (çoğul)
 * @param startingBalance
 *            ilk kez giriş yapan oyuncunun bakiyesi
 * @param maxBalance
 *            bir hesabın ulaşabileceği üst sınır
 * @param minTransfer
 *            minimum transfer tutarı
 * @param transferTax
 *            transferden alınan yüzde vergi (0–100)
 * @param baltopSize
 *            {@code /baltop} listesinde gösterilecek oyuncu sayısı
 */
public record EcoSettings(String currency, String displayName, String displayNamePlural,
		java.math.BigDecimal startingBalance, java.math.BigDecimal maxBalance, java.math.BigDecimal minTransfer,
		double transferTax, int baltopSize) {

	public static EcoSettings load(FileConfiguration config) {
		return new EcoSettings(config.getString("currency.key", "money"), config.getString("currency.name", "kredi"),
				config.getString("currency.name-plural", "kredi"),
				new java.math.BigDecimal(config.getString("economy.starting-balance", "100")),
				new java.math.BigDecimal(config.getString("economy.max-balance", "1000000000")),
				new java.math.BigDecimal(config.getString("economy.min-transfer", "1")),
				Math.max(0, Math.min(100, config.getDouble("economy.transfer-tax", 0))),
				Math.max(1, Math.min(100, config.getInt("economy.baltop-size", 10))));
	}
}
