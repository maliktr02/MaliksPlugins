package dev.maliks.eco.vault;

import dev.maliks.eco.MaliksEcoPlugin;
import dev.maliks.eco.api.FailureReason;
import dev.maliks.eco.api.TransactionResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/**
 * Vault bridge.
 *
 * <p>
 * The Vault API is synchronous; this bridge completes operations with a short
 * wait and returns a descriptive {@link EconomyResponse} message on failure.
 */
public final class VaultEconomyBridge implements Economy {

	private static final long TIMEOUT_SECONDS = 5L;

	private final MaliksEcoPlugin plugin;

	public VaultEconomyBridge(MaliksEcoPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean isEnabled() {
		return plugin.isEnabled();
	}

	@Override
	public String getName() {
		return "MaliksEco";
	}

	@Override
	public boolean hasBankSupport() {
		return false;
	}

	@Override
	public int fractionalDigits() {
		return 2;
	}

	@Override
	public String format(double amount) {
		return plugin.economyFormat().amount(BigDecimal.valueOf(amount));
	}

	@Override
	public String currencyNamePlural() {
		return plugin.settings().displayNamePlural();
	}

	@Override
	public String currencyNameSingular() {
		return plugin.settings().displayName();
	}

	@Override
	public boolean hasAccount(String playerName) {
		return hasAccount(Bukkit.getOfflinePlayer(playerName));
	}

	@Override
	public boolean hasAccount(OfflinePlayer player) {
		return await(plugin.economy().accountExists(player.getUniqueId(), currency()), false);
	}

	@Override
	public boolean hasAccount(String playerName, String worldName) {
		return hasAccount(playerName);
	}

	@Override
	public boolean hasAccount(OfflinePlayer player, String worldName) {
		return hasAccount(player);
	}

	@Override
	public double getBalance(String playerName) {
		return getBalance(Bukkit.getOfflinePlayer(playerName));
	}

	@Override
	public double getBalance(OfflinePlayer player) {
		return await(plugin.economy().balance(player.getUniqueId()), BigDecimal.ZERO).doubleValue();
	}

	@Override
	public double getBalance(String playerName, String world) {
		return getBalance(playerName);
	}

	@Override
	public double getBalance(OfflinePlayer player, String world) {
		return getBalance(player);
	}

	@Override
	public boolean has(String playerName, double amount) {
		return has(Bukkit.getOfflinePlayer(playerName), amount);
	}

	@Override
	public boolean has(OfflinePlayer player, double amount) {
		return getBalance(player) >= amount;
	}

	@Override
	public boolean has(String playerName, String worldName, double amount) {
		return has(playerName, amount);
	}

	@Override
	public boolean has(OfflinePlayer player, String worldName, double amount) {
		return has(player, amount);
	}

	@Override
	public EconomyResponse withdrawPlayer(String playerName, double amount) {
		return withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
	}

	@Override
	public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
		return response(player, plugin.economy().withdraw(player.getUniqueId(), currency(), BigDecimal.valueOf(amount),
				"vault-withdraw"), amount);
	}

	@Override
	public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
		return withdrawPlayer(playerName, amount);
	}

	@Override
	public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
		return withdrawPlayer(player, amount);
	}

	@Override
	public EconomyResponse depositPlayer(String playerName, double amount) {
		return depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
	}

	@Override
	public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
		return response(player,
				plugin.economy().deposit(player.getUniqueId(), currency(), BigDecimal.valueOf(amount), "vault-deposit"),
				amount);
	}

	@Override
	public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
		return depositPlayer(playerName, amount);
	}

	@Override
	public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
		return depositPlayer(player, amount);
	}

	@Override
	public EconomyResponse createBank(String name, String player) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse createBank(String name, OfflinePlayer player) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse deleteBank(String name) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse bankBalance(String name) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse bankHas(String name, double amount) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse bankWithdraw(String name, double amount) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse bankDeposit(String name, double amount) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse isBankOwner(String name, String playerName) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse isBankMember(String name, String playerName) {
		return notSupported(name);
	}

	@Override
	public EconomyResponse isBankMember(String name, OfflinePlayer player) {
		return notSupported(name);
	}

	@Override
	public List<String> getBanks() {
		return List.of();
	}

	@Override
	public boolean createPlayerAccount(String playerName) {
		return createPlayerAccount(Bukkit.getOfflinePlayer(playerName));
	}

	@Override
	public boolean createPlayerAccount(OfflinePlayer player) {
		plugin.economy().ensureAccount(player.getUniqueId(), currency());
		return true;
	}

	@Override
	public boolean createPlayerAccount(String playerName, String worldName) {
		return createPlayerAccount(playerName);
	}

	@Override
	public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
		return createPlayerAccount(player);
	}

	private String currency() {
		return plugin.settings().currency();
	}

	private EconomyResponse response(OfflinePlayer player, CompletableFuture<TransactionResult> future, double amount) {
		TransactionResult result = await(future,
				TransactionResult.failure(FailureReason.STORAGE_ERROR, BigDecimal.ZERO));
		if (result.success()) {
			return new EconomyResponse(amount, result.balance().doubleValue(), EconomyResponse.ResponseType.SUCCESS,
					null);
		}
		return new EconomyResponse(0, result.balance().doubleValue(), EconomyResponse.ResponseType.FAILURE,
				describe(result.reason()));
	}

	private static String describe(FailureReason reason) {
		return switch (reason) {
			case INSUFFICIENT_FUNDS -> "Insufficient funds";
			case SELF_TRANSFER -> "You cannot transfer to yourself";
			case INVALID_AMOUNT -> "Invalid amount";
			case LIMIT_EXCEEDED -> "Balance limit exceeded";
			case DUPLICATE_OPERATION -> "The operation was already applied";
			case STORAGE_ERROR -> "Database error";
		};
	}

	private static EconomyResponse notSupported(String bank) {
		return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED,
				"MaliksEco does not support bank accounts: " + bank);
	}

	private static <T> T await(CompletableFuture<T> future, T fallback) {
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			return fallback;
		} catch (Exception exception) {
			Bukkit.getLogger().log(Level.WARNING, "MaliksEco: Vault call did not complete", exception);
			return fallback;
		}
	}
}
