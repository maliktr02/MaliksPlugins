package dev.maliks.api.audit;

import java.util.Locale;

/**
 * Category of a recorded audit event.
 *
 * <p>
 * The lower-case {@link #key()} doubles as the configuration toggle name in
 * MaliksAudit (for example {@code log.block-break}). Block changes captured by
 * MaliksAudit's own listeners are stored in a dedicated block table and queried
 * by location; the block keys exist here so other modules can still record a
 * block-related event through {@link AuditService}.
 */
public enum AuditType {

	/** A block was destroyed. */
	BLOCK_BREAK,
	/** A block was placed. */
	BLOCK_PLACE,
	/** A chat message was sent. */
	CHAT,
	/** A command was executed. */
	COMMAND,
	/** A container was opened or used. */
	CONTAINER,
	/** A player died. */
	DEATH,
	/** A player joined or left. */
	SESSION,
	/** A player was teleported. */
	TELEPORT,
	/** A game mode changed. */
	GAME_MODE,
	/** A punishment was applied or revoked. */
	PUNISHMENT,
	/** Money moved between accounts. */
	ECONOMY,
	/** Anything a module wants to record under its own action name. */
	CUSTOM;

	/** Lower-case key used in configuration, storage and tab completion. */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Resolves a configuration or command key; {@code null} when unknown. */
	public static AuditType fromKey(String key) {
		if (key == null) {
			return null;
		}
		try {
			return valueOf(key.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}
}
