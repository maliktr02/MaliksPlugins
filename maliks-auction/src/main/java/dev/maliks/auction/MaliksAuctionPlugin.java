package dev.maliks.auction;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.auction.command.AuctionCommand;
import dev.maliks.auction.config.AuctionSettings;
import dev.maliks.auction.economy.EconomyBridge;
import dev.maliks.auction.economy.VaultEconomyBridge;
import dev.maliks.auction.engine.AuctionEngine;
import dev.maliks.auction.engine.AuctionEngine.Gateways;
import dev.maliks.auction.engine.AuctionEngine.Outcome;
import dev.maliks.auction.item.ItemSerializing;
import dev.maliks.auction.listener.AuctionListener;
import dev.maliks.auction.menu.AuctionMenus;
import dev.maliks.auction.storage.AuctionRepository;
import dev.maliks.auction.storage.AuctionRepository.Row;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksAuction: a player-to-player market.
 *
 * <p>
 * Items are serialized into listing rows and never exist as floating entities
 * or plugin storage folders. Money moves through Vault in escrow: purchases and
 * bids withdraw immediately, outbid players are refunded on the spot, and every
 * ownership change is an atomic compare-and-set so a race or a crash can leave
 * money claimable but never duplicated.
 */
public final class MaliksAuctionPlugin extends JavaPlugin {

	private MaliksAPI api;
	private volatile AuctionSettings settings;
	private AuctionRepository repository;
	private AuctionEngine engine;
	private EconomyBridge economy;
	private AuctionMenus menus;
	private MaliksTask sweepTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksAuction cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		api.messages().register(this);
		saveDefaultConfig();
		this.settings = AuctionSettings.load(getConfig());
		api.storage().applyMigrations("auction", getClassLoader(),
				List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

		this.repository = new AuctionRepository(api.storage());
		this.economy = new VaultEconomyBridge();
		this.engine = new AuctionEngine(settings, repository, new Bridge());
		this.menus = new AuctionMenus(this);

		getServer().getPluginManager().registerEvents(new AuctionListener(this), this);
		registerCommands();
		startSweeper();

		getLogger().info(() -> "MaliksAuction " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		if (sweepTask != null) {
			sweepTask.cancel();
		}
	}

	/** Reloads configuration and messages; listings are untouched. */
	public void reload() {
		reloadConfig();
		this.settings = AuctionSettings.load(getConfig());
		this.engine = new AuctionEngine(settings, repository, new Bridge());
		api.messages().reload();
		startSweeper();
	}

	private void registerCommands() {
		PluginCommand ah = getCommand("ah");
		if (ah != null) {
			ah.setExecutor(new AuctionCommand(this));
			ah.setTabCompleter(new AuctionCommand(this));
		} else {
			getLogger().warning("Command 'ah' is not declared in plugin.yml.");
		}
	}

	private void startSweeper() {
		if (sweepTask != null) {
			sweepTask.cancel();
		}
		sweepTask = api.scheduler()
				.runAsyncTimer(() -> engine.sweep().thenAccept(this::deliverOutcomes).exceptionally(failure -> {
					getLogger().log(Level.WARNING, "Auction sweep failed", failure);
					return null;
				}), settings.sweepSeconds(), settings.sweepSeconds(), java.util.concurrent.TimeUnit.SECONDS);
	}

	// ----------------------------------------------------------------- flows

	/** Lists the item the player holds; storage and money stay async. */
	public void sell(Player seller, org.bukkit.inventory.ItemStack held, BigDecimal price, boolean bin,
			long durationMinutes) {
		String blob = ItemSerializing.toBlob(held);
		if (blob == null) {
			messages().send(seller, "ah.no-item");
			return;
		}
		long cents = price.movePointRight(2).longValueExact();
		complete(engine.list(seller.getUniqueId(), blob, ItemSerializing.display(held), bin, cents, durationMinutes)
				.thenApply(List::of), this::deliverOutcomes);
	}

	/** Runs a market action and reports problems with one log line. */
	public void deliverOutcomes(List<Outcome> outcomes) {
		api.scheduler().runSync(() -> {
			for (Outcome outcome : outcomes) {
				Player target = Bukkit.getPlayer(outcome.player());
				if (target != null) {
					messages().send(target, outcome.key(), placeholders(outcome));
				}
			}
		});
	}

	private Placeholder[] placeholders(Outcome outcome) {
		return outcome.placeholders().entrySet().stream().map(entry -> Placeholder.of(entry.getKey(),
				entry.getValue() instanceof BigDecimal money ? format(money) : String.valueOf(entry.getValue())))
				.toArray(Placeholder[]::new);
	}

	/** Buys a buy-now listing shown to the viewer. */
	public void buy(Player buyer, Row row) {
		completeFuture(engine.buy(buyer.getUniqueId(), row.id(), buyer.getName()));
	}

	/** Places the next valid bid for the viewer. */
	public void bid(Player bidder, Row row) {
		completeFuture(engine.bid(bidder.getUniqueId(), row.id()));
	}

	/** Cancels the viewer's own listing. */
	public void cancel(Player seller, Row row) {
		completeFuture(engine.cancel(seller.getUniqueId(), row.id()));
	}

	/** Removes any listing as an admin; console admins get no outcome. */
	public void adminRemove(org.bukkit.command.CommandSender sender, Row row) {
		UUID admin = sender instanceof Player player ? player.getUniqueId() : null;
		completeFuture(engine.adminRemove(admin, row.id()));
	}

	private void completeFuture(CompletableFuture<List<Outcome>> future) {
		future.thenAccept(this::deliverOutcomes).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Auction action failed", failure);
			return null;
		});
	}

	/** Notifies a joined player about collectable items; safe from any thread. */
	public void notifyPending(Player player) {
		if (!settings.notifyOnJoin() || !player.isOnline()) {
			return;
		}
		repository.pendingFor(player.getUniqueId()).thenAccept(pending -> {
			if (!pending.isEmpty() && player.isOnline()) {
				api.scheduler().runSync(
						() -> messages().send(player, "ah.collect-notice", Placeholder.of("count", pending.size())));
			}
		}).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not count pending auction items", failure);
			return null;
		});
	}

	/** Opens the browse menu with the current active page. */
	public void openBrowse(Player viewer, int page) {
		complete(repository.activePage(45, (page - 1) * 45), rows -> menus.openBrowse(viewer, page, rows));
	}

	public void openConfirm(Player viewer, long id) {
		complete(repository.find(id), found -> {
			if (found.isEmpty()) {
				messages().send(viewer, "ah.not-found", Placeholder.of("id", id));
				return;
			}
			menus.openConfirm(viewer, found.get());
		});
	}

	/** Hands out everything the player is owed; only closes what fits. */
	public void collect(Player player) {
		complete(repository.pendingFor(player.getUniqueId()), pending -> {
			if (pending.isEmpty()) {
				messages().send(player, "ah.collect-empty");
				return;
			}
			int given = 0;
			for (Row row : pending) {
				java.util.Optional<org.bukkit.inventory.ItemStack> stack = ItemSerializing.fromBlob(row.item());
				if (stack.isEmpty()) {
					continue; // unknown blob: keep the row visible for admins
				}
				if (player.getInventory().addItem(stack.get()).isEmpty()) {
					markClosed(row.id());
					given++;
				}
			}
			if (given == 0) {
				messages().send(player, "ah.inventory-full");
			} else {
				messages().send(player, "ah.collect-done", Placeholder.of("count", given));
			}
		});
	}

	private void markClosed(long id) {
		repository.markClosed(id).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not close listing " + id, failure);
			return null;
		});
	}

	// ------------------------------------------------------------------ misc

	/** Completes a future with main-thread delivery and one log line. */
	public <T> void complete(CompletableFuture<T> future, Consumer<T> onSuccess) {
		future.thenAccept(value -> api.scheduler().runSync(() -> onSuccess.accept(value))).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Auction storage failed", failure);
			return null;
		});
	}

	/** Formats money through Vault when one is registered. */
	public String format(BigDecimal amount) {
		if (amount == null) {
			return "";
		}
		return economy.available() ? economy.format(amount) : amount.toPlainString();
	}

	/** Best known name for a player id; falls back to "Unknown". */
	public String displayName(UUID player) {
		Player online = Bukkit.getPlayer(player);
		if (online != null) {
			return online.getName();
		}
		String cached = Bukkit.getOfflinePlayer(player).getName();
		return cached != null ? cached : "Unknown";
	}

	/**
	 * Plain display name of a listed item; "listing &lt;id&gt;" for unknown blobs.
	 */
	public String itemDisplay(Row row) {
		return ItemSerializing.fromBlob(row.item()).map(ItemSerializing::display)
				.orElseGet(() -> "listing " + row.id());
	}

	public AuctionSettings settings() {
		return settings;
	}

	public AuctionEngine engine() {
		return engine;
	}

	public AuctionRepository repository() {
		return repository;
	}

	public AuctionMenus menus() {
		return menus;
	}

	public dev.maliks.api.menu.MenuService menuService() {
		return api.services().require(dev.maliks.api.menu.MenuService.class);
	}

	public EconomyBridge economy() {
		return economy;
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	/** Bridges the engine to Vault and the server clock. */
	private final class Bridge implements Gateways {

		@Override
		public long now() {
			return System.currentTimeMillis();
		}

		@Override
		public boolean withdraw(UUID player, BigDecimal amount) {
			return economy.available() && economy.withdraw(player, amount);
		}

		@Override
		public boolean deposit(UUID player, BigDecimal amount) {
			return economy.available() && economy.deposit(player, amount);
		}

		@Override
		public String displayName(Row row) {
			return itemDisplay(row);
		}
	}
}
