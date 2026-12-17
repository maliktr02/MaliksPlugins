package dev.maliks.shop;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditService;
import dev.maliks.api.audit.AuditType;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuService;
import dev.maliks.shop.command.ShopAdminCommand;
import dev.maliks.shop.command.ShopCommand;
import dev.maliks.shop.config.ShopCategory;
import dev.maliks.shop.config.ShopItem;
import dev.maliks.shop.config.ShopSettings;
import dev.maliks.shop.grant.EconomyBridge;
import dev.maliks.shop.grant.NoopEconomyBridge;
import dev.maliks.shop.grant.VaultEconomyBridge;
import dev.maliks.shop.limits.PurchaseLimits;
import dev.maliks.shop.menu.ShopMenus;
import dev.maliks.shop.pricing.DynamicPricing;
import dev.maliks.shop.pricing.MarketState;
import dev.maliks.shop.storage.ShopRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksShop: menu-driven buy and sell with dynamic prices and per-player
 * purchase limits.
 *
 * <p>
 * Money flows through Vault (MaliksEco registers a provider), prices move with
 * the net traded amount stored in {@code shop_market}, and purchase counters
 * live in {@code shop_purchases} behind an in-memory cache so menu clicks never
 * wait on the database. Trades are recorded through the Core
 * {@link AuditService} contract.
 */
public final class MaliksShopPlugin extends JavaPlugin {

	private MaliksAPI api;
	private MenuService menus;
	private ShopSettings settings;
	private ShopRepository repository;
	private PurchaseLimits limits;
	private final MarketState market = new MarketState();
	private ShopMenus shopMenus;
	private EconomyBridge economy;
	private AuditService audit;
	private MaliksTask decayTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksShop cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.menus = api.services().find(MenuService.class).orElse(null);
		if (menus == null) {
			getLogger().severe("The Core menu service is missing. MaliksShop cannot run without it.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		saveDefaultConfig();
		this.settings = ShopSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("shop", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the shop schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new ShopRepository(api.storage());
		this.limits = new PurchaseLimits(repository, settings);
		this.shopMenus = new ShopMenus(this);
		this.economy = hookEconomy();
		this.audit = AuditService.findOrNoop(api.services());

		repository.loadMarket().thenAccept(snapshot -> {
			market.loadAll(snapshot);
			getLogger().info("Market counters loaded for " + snapshot.size() + " items.");
		}).exceptionally(error -> {
			getLogger().log(Level.WARNING, "Could not load market counters; prices start at their base.", error);
			return null;
		});

		getServer().getPluginManager().registerEvents(new ShopListener(), this);
		registerCommands();
		startDecayTask();

		if (settings.empty()) {
			getLogger().warning("No tradable items are configured; /shop will explain itself.");
		}
		if (!economy.available()) {
			getLogger().info("No Vault economy provider detected; trading is closed until one appears.");
		}
		getLogger().info(() -> "MaliksShop " + getPluginMeta().getVersion() + " enabled (categories: "
				+ settings.categories().size() + ", items: " + settings.items().size() + ", dynamic: "
				+ settings.dynamicEnabled() + ")");
	}

	@Override
	public void onDisable() {
		if (decayTask != null) {
			decayTask.cancel();
		}
	}

	/** Reloads configuration and messages; the market cache stays warm. */
	public void reload() {
		reloadConfig();
		this.settings = ShopSettings.load(getConfig());
		limits.clearCache();
		api.messages().reload();
		startDecayTask();
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public ShopSettings settings() {
		return settings;
	}

	public ShopRepository repository() {
		return repository;
	}

	public PurchaseLimits limits() {
		return limits;
	}

	public MarketState market() {
		return market;
	}

	public ShopMenus shopMenus() {
		return shopMenus;
	}

	public EconomyBridge economy() {
		return economy;
	}

	// ------------------------------------------------------------------ trading

	/** Buys up to {@code requested} units and reopens the category menu. */
	public void buy(Player player, ShopItem item, int requested) {
		if (!economy.available()) {
			messages().send(player, "shop.economy-unavailable");
			return;
		}
		if (!item.buyable()) {
			messages().send(player, "shop.cannot-buy", Placeholder.of("item", ShopMenus.plain(item.displayName())));
			return;
		}
		int units = requested;
		if (!player.hasPermission("maliks.shop.limits.bypass") && item.purchaseLimit() > 0) {
			int used = limits.used(player.getUniqueId(), item.id());
			int remaining = item.purchaseLimit() - used;
			if (remaining <= 0) {
				messages().send(player, "shop.limit-reached",
						Placeholder.of("item", ShopMenus.plain(item.displayName())),
						Placeholder.of("used", String.valueOf(used)),
						Placeholder.of("limit", String.valueOf(item.purchaseLimit())));
				return;
			}
			units = Math.min(units, remaining);
		}

		BigDecimal unit = shopMenus.effectiveUnit(settings, item, true);
		BigDecimal total = DynamicPricing.total(unit, units);
		if (economy.balance(player.getUniqueId()).compareTo(total) < 0
				|| !economy.withdraw(player.getUniqueId(), total)) {
			messages().send(player, "shop.not-enough-money",
					Placeholder.of("price", ShopRepository.format(total, settings.currencySymbol())),
					Placeholder.of("balance",
							ShopRepository.format(economy.balance(player.getUniqueId()), settings.currencySymbol())));
			return;
		}

		Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(item.material(), units));
		if (!leftover.isEmpty()) {
			leftover.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
			messages().send(player, "shop.inventory-full");
		}

		market.apply(item.id(), units, 0);
		limits.record(settings, player.getUniqueId(), item.id(), units);
		repository.adjustMarket(item.id(), units, 0).exceptionally(error -> {
			getLogger().log(Level.WARNING, "Could not persist the market counter for " + item.id(), error);
			return null;
		});
		audit.record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "shop-buy", player.getUniqueId(),
				player.getName(), describe(item, units, total)));

		messages().send(player, "shop.bought", Placeholder.of("amount", String.valueOf(units)),
				Placeholder.of("item", ShopMenus.plain(item.displayName())),
				Placeholder.of("price", ShopRepository.format(total, settings.currencySymbol())));

		categories(item).ifPresent(category -> menus.open(player, shopMenus.items(settings, category, player)));
	}

	/** Sells up to {@code requested} matching units and reopens the sell menu. */
	public void sell(Player player, ShopItem item, int requested) {
		if (!economy.available()) {
			messages().send(player, "shop.economy-unavailable");
			return;
		}
		if (!item.sellable()) {
			messages().send(player, "shop.cannot-sell", Placeholder.of("item", ShopMenus.plain(item.displayName())));
			return;
		}
		int units = Math.min(requested, countSellable(player, item));
		if (units <= 0) {
			messages().send(player, "shop.no-sellables");
			return;
		}

		BigDecimal unit = shopMenus.effectiveUnit(settings, item, false);
		BigDecimal total = DynamicPricing.total(unit, units);
		player.getInventory().removeItem(new ItemStack(item.material(), units));
		if (!economy.deposit(player.getUniqueId(), total)) {
			player.getInventory().addItem(new ItemStack(item.material(), units));
			messages().send(player, "shop.economy-unavailable");
			return;
		}

		market.apply(item.id(), 0, units);
		repository.adjustMarket(item.id(), 0, units).exceptionally(error -> {
			getLogger().log(Level.WARNING, "Could not persist the market counter for " + item.id(), error);
			return null;
		});
		audit.record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "shop-sell", player.getUniqueId(),
				player.getName(), describe(item, units, total)));

		messages().send(player, "shop.sold", Placeholder.of("amount", String.valueOf(units)),
				Placeholder.of("item", ShopMenus.plain(item.displayName())),
				Placeholder.of("price", ShopRepository.format(total, settings.currencySymbol())));

		if (countSellable(player, item) > 0) {
			menus.open(player, shopMenus.sell(settings, player));
		}
	}

	/** Plain (unmodified) copies of the item's material in the inventory. */
	public int countSellable(Player player, ShopItem item) {
		ItemStack plain = new ItemStack(item.material());
		int count = 0;
		for (ItemStack stack : player.getInventory().getStorageContents()) {
			if (stack != null && stack.isSimilar(plain)) {
				count += stack.getAmount();
			}
		}
		return count;
	}

	/** Opens the sell menu, or explains why it would be empty. */
	public void openSell(Player player) {
		boolean any = settings.items().values().stream()
				.anyMatch(item -> item.sellable() && countSellable(player, item) > 0);
		if (!any) {
			messages().send(player, "shop.no-sellables");
			return;
		}
		menus.open(player, shopMenus.sell(settings, player));
	}

	/** Opens the category overview. */
	public void openCategories(Player player) {
		menus.open(player, shopMenus.categories(settings));
	}

	/** Opens one category's buy menu. */
	public void openCategory(Player player, String categoryId) {
		ShopSettings loaded = settings;
		ShopCategory category = loaded.categories().get(categoryId.toLowerCase(Locale.ROOT));
		if (category == null) {
			messages().send(player, "shop.unknown-category", Placeholder.of("category", categoryId));
			return;
		}
		menus.open(player, shopMenus.items(loaded, category, player));
	}

	private Optional<ShopCategory> categories(ShopItem item) {
		return Optional.ofNullable(settings.categories().get(item.id().substring(0, item.id().indexOf('.'))));
	}

	private String describe(ShopItem item, int units, BigDecimal total) {
		return item.id() + " x" + units + " for " + ShopRepository.format(total, settings.currencySymbol());
	}

	// ------------------------------------------------------------------- wiring

	private EconomyBridge hookEconomy() {
		Plugin vault = Bukkit.getPluginManager().getPlugin("Vault");
		if (vault == null || !vault.isEnabled()) {
			return new NoopEconomyBridge();
		}
		try {
			Class.forName("net.milkbowl.vault.economy.Economy");
			return new VaultEconomyBridge();
		} catch (ClassNotFoundException exception) {
			getLogger().warning("Vault is present but its economy API could not be loaded.");
			return new NoopEconomyBridge();
		}
	}

	private void startDecayTask() {
		if (decayTask != null) {
			decayTask.cancel();
			decayTask = null;
		}
		if (!settings.dynamicEnabled() || settings.decayIntervalHours() <= 0) {
			return;
		}
		long hours = settings.decayIntervalHours();
		decayTask = api.scheduler().runAsyncTimer(this::decayQuietly, hours, hours, TimeUnit.HOURS);
	}

	private void decayQuietly() {
		try {
			repository.replaceMarket(market.decay(settings.decayMultiplier())).join();
		} catch (Exception exception) {
			getLogger().log(Level.WARNING, "Market decay failed", exception);
		}
	}

	private void registerCommands() {
		PluginCommand shop = getCommand("shop");
		if (shop != null) {
			ShopCommand executor = new ShopCommand(this);
			shop.setExecutor(executor);
			shop.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'shop' is not declared in plugin.yml.");
		}
		PluginCommand admin = getCommand("shopadmin");
		if (admin != null) {
			ShopAdminCommand executor = new ShopAdminCommand(this);
			admin.setExecutor(executor);
			admin.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'shopadmin' is not declared in plugin.yml.");
		}
	}

	/** Preloads purchase counters when a player joins. */
	private final class ShopListener implements Listener {

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onJoin(PlayerJoinEvent event) {
			Player player = event.getPlayer();
			limits.preload(settings, player.getUniqueId()).exceptionally(error -> {
				getLogger().log(Level.WARNING, "Could not preload purchase limits for " + player.getName(), error);
				return null;
			});
		}
	}
}
