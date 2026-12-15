package dev.maliks.api.menu;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.kyori.adventure.text.Component;

/**
 * Immutable chest menu: a title, a size and items by slot.
 *
 * <pre>{@code
 * Menu menu = Menu.builder(Component.text("Rewards")).size(27)
 * 		.item(13, MenuItem.of(icon, click -> doSomething(click.viewer()))).build();
 * menuService.open(player, menu);
 * }</pre>
 */
public final class Menu {

	public static final int ROW_SIZE = 9;
	public static final int MAX_SIZE = 54;

	private final Component title;
	private final int size;
	private final Map<Integer, MenuItem> items;

	private Menu(Component title, int size, Map<Integer, MenuItem> items) {
		this.title = title;
		this.size = size;
		this.items = Collections.unmodifiableMap(items);
	}

	public static Builder builder(Component title) {
		return new Builder(title);
	}

	public Component title() {
		return title;
	}

	/** Inventory size: a multiple of 9 between 9 and 54. */
	public int size() {
		return size;
	}

	/** Items keyed by slot. The map is unmodifiable. */
	public Map<Integer, MenuItem> items() {
		return items;
	}

	public Optional<MenuItem> item(int slot) {
		return Optional.ofNullable(items.get(slot));
	}

	/** Fluent builder; validates the size when {@link #build()} is called. */
	public static final class Builder {

		private final Component title;
		private int size = 27;
		private final Map<Integer, MenuItem> items = new LinkedHashMap<>();
		private MenuItem filler;

		private Builder(Component title) {
			this.title = Objects.requireNonNull(title, "title");
		}

		/** Sets the inventory size (multiple of 9, 9-54). */
		public Builder size(int size) {
			this.size = size;
			return this;
		}

		/** Places an item, replacing any previous item in that slot. */
		public Builder item(int slot, MenuItem item) {
			Objects.requireNonNull(item, "item");
			items.put(slot, item);
			return this;
		}

		/** Removes the item in a slot. */
		public Builder clear(int slot) {
			items.remove(slot);
			return this;
		}

		/** Fills every still-empty slot with the same item when built. */
		public Builder fill(MenuItem filler) {
			this.filler = Objects.requireNonNull(filler, "filler");
			return this;
		}

		public Menu build() {
			if (size < ROW_SIZE || size > MAX_SIZE || size % ROW_SIZE != 0) {
				throw new IllegalArgumentException("Menu size must be a multiple of 9 between 9 and 54: " + size);
			}
			Map<Integer, MenuItem> resolved = new LinkedHashMap<>();
			if (filler != null) {
				for (int slot = 0; slot < size; slot++) {
					resolved.put(slot, filler);
				}
			}
			for (Map.Entry<Integer, MenuItem> entry : items.entrySet()) {
				int slot = entry.getKey();
				if (slot < 0 || slot >= size) {
					throw new IllegalArgumentException("Slot " + slot + " is outside a menu of size " + size);
				}
				resolved.put(slot, entry.getValue());
			}
			return new Menu(title, size, resolved);
		}
	}
}
