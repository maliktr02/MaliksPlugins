package dev.maliks.api.moderation;

/**
 * Kind of punishment MaliksModeration can store.
 *
 * <p>
 * Every type is written to the database so staff can review what happened; only
 * {@link #BAN} and {@link #MUTE} affect gameplay.
 */
public enum PunishmentType {

	/** Prevents the player from joining. */
	BAN,
	/** Prevents the player from chatting. */
	MUTE,
	/** Records a warning without restricting the player. */
	WARN,
	/** Disconnects an online player; recorded for history only. */
	KICK;

	/** Lower-case key used in messages and tab completion. */
	public String key() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
