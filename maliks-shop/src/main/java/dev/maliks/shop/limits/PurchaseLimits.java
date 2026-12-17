package dev.maliks.shop.limits;

import dev.maliks.shop.config.ShopSettings;
import dev.maliks.shop.storage.ShopRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player purchase counters for the current limit period.
 *
 * <p>
 * The counters are an in-memory cache over {@code shop_purchases}: menus and
 * buy clicks read them synchronously, purchases write through asynchronously,
 * and crossing a period boundary drops the whole cache.
 */
public final class PurchaseLimits {

	private static final DateTimeFormatter DAILY = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT);
	private static final DateTimeFormatter HOURLY = DateTimeFormatter.ofPattern("yyyyMMddHH", Locale.ROOT);

	private final ShopRepository repository;
	private final Map<UUID, Map<String, Integer>> cache = new ConcurrentHashMap<>();

	private volatile String periodKey;

	public PurchaseLimits(ShopRepository repository, ShopSettings settings) {
		this.repository = repository;
		this.periodKey = periodKey(settings, LocalDateTime.now());
	}

	/**
	 * The period key that applies right now; {@code null} when limits never reset.
	 */
	public static String periodKey(ShopSettings settings, LocalDateTime now) {
		return switch (settings.limitPeriod()) {
			case HOURLY -> "h" + HOURLY.format(now);
			case DAILY -> "d" + DAILY.format(now.minusHours(settings.resetHour()));
			case NONE -> "all";
		};
	}

	/** Rolls the cache over when the period changed and returns the active key. */
	public String currentPeriod(ShopSettings settings) {
		String now = periodKey(settings, LocalDateTime.now());
		if (!now.equals(periodKey)) {
			synchronized (this) {
				if (!now.equals(periodKey)) {
					periodKey = now;
					cache.clear();
				}
			}
		}
		return periodKey;
	}

	/** Loads one player's counters for the active period into the cache. */
	public CompletableFuture<Void> preload(ShopSettings settings, UUID player) {
		String key = currentPeriod(settings);
		return repository.loadPurchases(player, key).thenAccept(rows -> cache.put(player, rows));
	}

	/** Bought units of one item this period from the cache; 0 when unknown. */
	public int used(UUID player, String item) {
		Map<String, Integer> rows = cache.get(player);
		return rows == null ? 0 : rows.getOrDefault(item, 0);
	}

	/** Records a purchase in the cache and in storage. */
	public void record(ShopSettings settings, UUID player, String item, int units) {
		String key = currentPeriod(settings);
		cache.computeIfAbsent(player, id -> new ConcurrentHashMap<>()).merge(item, units, Integer::sum);
		repository.addPurchase(player, item, key, units).exceptionally(error -> {
			error.printStackTrace();
			return null;
		});
	}

	/**
	 * Clears cached and stored counters; {@code item == null} clears everything.
	 */
	public CompletableFuture<Void> reset(ShopSettings settings, UUID player, String item) {
		Map<String, Integer> rows = cache.get(player);
		if (rows != null) {
			if (item == null) {
				cache.remove(player);
			} else {
				rows.remove(item);
			}
		}
		return repository.clearPurchases(player, item);
	}

	/** Drops the whole cache (reload). */
	public void clearCache() {
		cache.clear();
	}
}
