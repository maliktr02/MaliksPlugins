package dev.maliks.shop.storage;

import dev.maliks.api.MaliksStorage;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the shop tables. */
public final class ShopRepository {

	private final MaliksStorage storage;

	public ShopRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Every stored market counter as {@code item -> {bought, sold}}. */
	public CompletableFuture<Map<String, long[]>> loadMarket() {
		return storage
				.query("SELECT item, bought, sold FROM shop_market",
						resultSet -> new String[]{resultSet.getString("item"),
								String.valueOf(resultSet.getLong("bought")), String.valueOf(resultSet.getLong("sold"))})
				.thenApply(rows -> {
					Map<String, long[]> market = new HashMap<>();
					for (String[] row : rows) {
						market.put(row[0], new long[]{Long.parseLong(row[1]), Long.parseLong(row[2])});
					}
					return market;
				});
	}

	/** Adds one trade to the stored counters, inserting the row when missing. */
	public CompletableFuture<Void> adjustMarket(String item, long boughtDelta, long soldDelta) {
		return storage.update(marketUpsert(), item, boughtDelta, soldDelta).thenApply(ignored -> null);
	}

	/**
	 * Rewrites every stored counter to the decayed value inside one transaction.
	 */
	public CompletableFuture<Void> replaceMarket(Map<String, long[]> counters) {
		if (counters.isEmpty()) {
			return CompletableFuture.completedFuture(null);
		}
		Map<String, long[]> copy = new HashMap<>(counters);
		return storage.transaction(executor -> {
			for (Map.Entry<String, long[]> entry : copy.entrySet()) {
				executor.update("UPDATE shop_market SET bought = ?, sold = ? WHERE item = ?", entry.getValue()[0],
						entry.getValue()[1], entry.getKey());
			}
			return null;
		}).thenApply(ignored -> null);
	}

	/** Clears market counters; {@code item == null} clears every item. */
	public CompletableFuture<Void> clearMarket(String item) {
		return item == null
				? storage.update("DELETE FROM shop_market").thenApply(ignored -> null)
				: storage.update("DELETE FROM shop_market WHERE item = ?", item).thenApply(ignored -> null);
	}

	/** Purchased units per item for one player inside one period. */
	public CompletableFuture<Map<String, Integer>> loadPurchases(UUID player, String periodKey) {
		return storage.query("SELECT item, units FROM shop_purchases WHERE player_uuid = ? AND period_key = ?",
				resultSet -> new Object[]{resultSet.getString("item"), resultSet.getInt("units")}, player.toString(),
				periodKey).thenApply(rows -> {
					Map<String, Integer> purchases = new HashMap<>();
					for (Object[] row : rows) {
						purchases.put((String) row[0], (Integer) row[1]);
					}
					return purchases;
				});
	}

	/**
	 * Adds bought units for one item and period, inserting the row when missing.
	 */
	public CompletableFuture<Void> addPurchase(UUID player, String item, String periodKey, int units) {
		return storage.update(purchaseUpsert(), player.toString(), item, periodKey, units).thenApply(ignored -> null);
	}

	/**
	 * Deletes purchase rows; {@code item == null} deletes every item of the player.
	 */
	public CompletableFuture<Void> clearPurchases(UUID player, String item) {
		return item == null
				? storage.update("DELETE FROM shop_purchases WHERE player_uuid = ?", player.toString())
						.thenApply(ignored -> null)
				: storage.update("DELETE FROM shop_purchases WHERE player_uuid = ? AND item = ?", player.toString(),
						item).thenApply(ignored -> null);
	}

	private String marketUpsert() {
		return switch (storage.dialect()) {
			case "mysql" -> "INSERT INTO shop_market (item, bought, sold) VALUES (?, ?, ?)"
					+ " ON DUPLICATE KEY UPDATE bought = bought + VALUES(bought), sold = sold + VALUES(sold)";
			default -> "INSERT INTO shop_market (item, bought, sold) VALUES (?, ?, ?)"
					+ " ON CONFLICT (item) DO UPDATE SET bought = shop_market.bought + excluded.bought,"
					+ " sold = shop_market.sold + excluded.sold";
		};
	}

	private String purchaseUpsert() {
		return switch (storage.dialect()) {
			case "mysql" -> "INSERT INTO shop_purchases (player_uuid, item, period_key, units) VALUES (?, ?, ?, ?)"
					+ " ON DUPLICATE KEY UPDATE units = units + VALUES(units)";
			default -> "INSERT INTO shop_purchases (player_uuid, item, period_key, units) VALUES (?, ?, ?, ?)"
					+ " ON CONFLICT (player_uuid, item, period_key) DO UPDATE SET"
					+ " units = shop_purchases.units + excluded.units";
		};
	}

	/** Formats money with the module's currency symbol. */
	public static String format(BigDecimal amount, String symbol) {
		return symbol + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
	}
}
