package dev.maliks.kits.grant;

import dev.maliks.kits.config.KitDefinition;
import java.util.UUID;

/** Hands out a claimed kit (items, commands, messages). */
@FunctionalInterface
public interface KitGiver {

	/**
	 * Grants the kit exactly once, after the cooldown or one-time claim was
	 * recorded.
	 */
	void give(UUID player, KitDefinition kit);
}
