package dev.maliks.backpack.storage;

import dev.maliks.api.MaliksStorage;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Row-per-slot storage for backpack contents. A save is one transaction that
 * clears and rewrites the player's rows for one backpack, so the database
 * always reflects the last closed window.
 */
public final class BackpackRepository {

	private final MaliksStorage storage;

	public BackpackRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** One stored item at a fixed slot. */
	public record SlotItem(int slot, String blob) {
	}

	/** Stored items ordered by slot. */
	public CompletableFuture<List<SlotItem>> load(UUID owner, String backpack) {
		return storage.query("SELECT slot, item FROM backpack_items WHERE owner = ? AND backpack = ? ORDER BY slot",
				result -> new SlotItem(result.getInt("slot"), result.getString("item")), owner.toString(), backpack);
	}

	/** Replaces all stored items of one backpack; returns the rows written. */
	public CompletableFuture<Integer> save(UUID owner, String backpack, List<SlotItem> items) {
		return storage.transaction(tx -> {
			tx.update("DELETE FROM backpack_items WHERE owner = ? AND backpack = ?", owner.toString(), backpack);
			for (SlotItem item : items) {
				tx.update("INSERT INTO backpack_items (owner, backpack, slot, item) VALUES (?, ?, ?, ?)",
						owner.toString(), backpack, item.slot(), item.blob());
			}
			return items.size();
		});
	}
}
