package dev.maliks.npc;

import java.util.Locale;

/**
 * What happens when a player triggers an NPC.
 *
 * <p>
 * Menu entry points (shop, rewards, kits) are covered by {@link #PLAYER} with
 * the module's command as data; the NPC module never depends on another module
 * to open its menus.
 */
public enum NpcAction {

	/** Nothing happens. */
	NONE,
	/** Run {@code data} as the clicking player. */
	PLAYER,
	/** Run {@code data} from the console. */
	CONSOLE,
	/** Send {@code data} as MiniMessage to the clicking player. */
	MESSAGE;

	/** Parses the action name; {@code null} when unknown. */
	public static NpcAction parse(String value) {
		if (value == null) {
			return null;
		}
		try {
			return valueOf(value.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	/** Lower-case name used in messages and tab completion. */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}
}
