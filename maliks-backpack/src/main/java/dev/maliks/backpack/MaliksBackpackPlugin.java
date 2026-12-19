package dev.maliks.backpack;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.api.inventory.VirtualInventoryService;
import dev.maliks.backpack.command.BackpackCommand;
import dev.maliks.backpack.config.BackpackSettings;
import dev.maliks.backpack.item.ItemSerializing;
import dev.maliks.backpack.storage.BackpackRepository;
import dev.maliks.backpack.storage.BackpackRepository.SlotItem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksBackpack: config-sized storage chests backed by the database.
 *
 * <p>
 * Windows are opened through Core's {@link VirtualInventoryService}, so item
 * movement is vanilla; contents live in {@code backpack_items} rows (one YAML
 * blob per slot) and only leave the database while a window is open. Every
 * close, logout or shutdown runs exactly one save, and saves for one player are
 * chained so a quick reopen can never read stale rows.
 */
public final class MaliksBackpackPlugin extends JavaPlugin {

	private MaliksAPI api;
	private volatile BackpackSettings settings;
	private BackpackRepository repository;
	private VirtualInventoryService virtualInventories;
	private final Map<UUID, CompletableFuture<Void>> chains = new ConcurrentHashMap<>();

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksBackpack cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.virtualInventories = api.services().find(VirtualInventoryService.class).orElse(null);
		if (virtualInventories == null) {
			getLogger().severe("This MaliksCore does not provide VirtualInventoryService; update MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		api.messages().register(this);
		saveDefaultConfig();
		this.settings = BackpackSettings.load(getConfig());
		api.storage().applyMigrations("backpack", getClassLoader(),
				List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

		this.repository = new BackpackRepository(api.storage());
		registerCommands();

		getLogger().info(() -> "MaliksBackpack " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		// Close any still-open window: the service hands the contents back and
		// the normal save chain runs, then wait for the database writes while
		// Core's storage pool is still alive.
		if (virtualInventories != null) {
			for (Player player : Bukkit.getOnlinePlayers()) {
				if (virtualInventories.isOpen(player)) {
					player.closeInventory();
				}
			}
		}
		List<CompletableFuture<Void>> pending = List.copyOf(chains.values());
		if (pending.isEmpty()) {
			return;
		}
		try {
			CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).get(15, TimeUnit.SECONDS);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
		} catch (Exception failure) {
			getLogger().log(Level.SEVERE, "Backpack saves did not finish within 15 seconds", failure);
		}
	}

	/** Reloads configuration and messages; stored items are untouched. */
	public void reload() {
		reloadConfig();
		this.settings = BackpackSettings.load(getConfig());
		api.messages().reload();
	}

	private void registerCommands() {
		PluginCommand backpack = getCommand("backpack");
		if (backpack != null) {
			backpack.setExecutor(new BackpackCommand(this));
			backpack.setTabCompleter(new BackpackCommand(this));
		} else {
			getLogger().warning("Command 'backpack' is not declared in plugin.yml.");
		}
	}

	// ----------------------------------------------------------------- flows

	/** Loads one backpack and opens it as a free-movement window. */
	public void open(Player player, BackpackSettings.Backpack backpack) {
		if (virtualInventories.isOpen(player)) {
			messages().send(player, "bp.busy");
			return;
		}
		UUID owner = player.getUniqueId();
		chain(owner).whenComplete((ignored, failure) -> api.scheduler().runSync(() -> {
			if (!player.isOnline()) {
				return;
			}
			complete(repository.load(owner, backpack.id()), rows -> {
				if (virtualInventories.isOpen(player)) {
					return;
				}
				int size = effectiveSize(backpack.slots(), rows);
				List<ItemStack> contents = new ArrayList<>(Collections.nCopies(size, null));
				for (SlotItem row : rows) {
					if (row.slot() >= 0 && row.slot() < size) {
						ItemSerializing.fromBlob(row.blob()).ifPresent(item -> contents.set(row.slot(), item));
					}
				}
				virtualInventories.open(player, backpack.display(), size, contents,
						snapshot -> flush(owner, player.getName(), backpack.id(), snapshot));
			});
		}));
	}

	/** Encodes a window snapshot and queues one chained save. */
	private void flush(UUID owner, String name, String backpack, List<ItemStack> snapshot) {
		List<SlotItem> rows = new ArrayList<>();
		for (int slot = 0; slot < snapshot.size(); slot++) {
			String blob = ItemSerializing.toBlob(snapshot.get(slot));
			if (blob != null) {
				rows.add(new SlotItem(slot, blob));
			}
		}
		CompletableFuture<Void> next = chain(owner).exceptionally(ignored -> null)
				.thenCompose(ignored -> repository.save(owner, backpack, rows)).thenAccept(count -> {
				}).exceptionally(failure -> {
					getLogger().log(Level.SEVERE, "Could not save backpack " + backpack + " of " + name, failure);
					Player online = Bukkit.getPlayer(owner);
					if (online != null) {
						api.scheduler().runSync(() -> messages().send(online, "bp.save-failed"));
					}
					return null;
				});
		chains.put(owner, next);
		next.whenComplete((ignored, failure) -> chains.remove(owner, next));
	}

	/** The player's save chain; new saves wait for the previous one. */
	private CompletableFuture<Void> chain(UUID owner) {
		return chains.computeIfAbsent(owner, key -> CompletableFuture.completedFuture(null));
	}

	/** The configured size, widened to show any stored row beyond it. */
	public static int effectiveSize(int configuredSlots, List<SlotItem> rows) {
		int size = configuredSlots;
		for (SlotItem row : rows) {
			size = Math.max(size, (row.slot() / 9 + 1) * 9);
		}
		return Math.min(54, Math.max(9, size));
	}

	// ------------------------------------------------------------------ misc

	/** Completes a storage future with main-thread delivery and one log line. */
	public <T> void complete(CompletableFuture<T> future, Consumer<T> onSuccess) {
		future.thenAccept(value -> api.scheduler().runSync(() -> onSuccess.accept(value))).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Backpack storage failed", failure);
			return null;
		});
	}

	public BackpackSettings settings() {
		return settings;
	}

	public BackpackRepository repository() {
		return repository;
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	/** Sends a plain message key to the sender; used by the command. */
	public void send(org.bukkit.command.CommandSender target, String key, Placeholder... placeholders) {
		messages().send(target, key, placeholders);
	}
}
