package dev.maliks.mail.economy;

import java.math.BigDecimal;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Vault-backed economy bridge. The provider is looked up on each call, so
 * MaliksEco may register its Vault service before or after this module.
 */
public final class VaultEconomyBridge implements EconomyBridge {

	private Economy economy() {
		RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
		return registration == null ? null : registration.getProvider();
	}

	@Override
	public boolean available() {
		return economy() != null;
	}

	@Override
	public BigDecimal balance(UUID player) {
		Economy economy = economy();
		if (economy == null) {
			return BigDecimal.ZERO;
		}
		OfflinePlayer offline = Bukkit.getOfflinePlayer(player);
		return BigDecimal.valueOf(economy.getBalance(offline));
	}

	@Override
	public boolean deposit(UUID player, BigDecimal amount) {
		Economy economy = economy();
		if (economy == null || amount == null || amount.signum() <= 0) {
			return false;
		}
		OfflinePlayer offline = Bukkit.getOfflinePlayer(player);
		EconomyResponse response = economy.depositPlayer(offline, amount.doubleValue());
		return response != null && response.transactionSuccess();
	}

	@Override
	public boolean withdraw(UUID player, BigDecimal amount) {
		Economy economy = economy();
		if (economy == null || amount == null || amount.signum() <= 0) {
			return false;
		}
		OfflinePlayer offline = Bukkit.getOfflinePlayer(player);
		EconomyResponse response = economy.withdrawPlayer(offline, amount.doubleValue());
		return response != null && response.transactionSuccess();
	}

	@Override
	public String format(BigDecimal amount) {
		Economy economy = economy();
		return economy == null || amount == null
				? amount == null ? "" : amount.toPlainString()
				: economy.format(amount.doubleValue());
	}
}
