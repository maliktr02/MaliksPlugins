package dev.maliks.audit.log;

import java.util.Objects;
import java.util.UUID;

/**
 * One recorded block change, stored in {@code block_history} and queried by
 * position.
 *
 * @param createdAt
 *            epoch millis
 * @param player
 *            who changed the block
 * @param playerName
 *            name the player had at that moment
 * @param world
 *            world name
 * @param x
 *            block x
 * @param y
 *            block y
 * @param z
 *            block z
 * @param action
 *            {@code break} or {@code place}
 * @param material
 *            material name of the affected block state
 */
public record BlockChange(long createdAt, UUID player, String playerName, String world, int x, int y, int z,
		String action, String material) {

	public BlockChange {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(playerName, "playerName");
		Objects.requireNonNull(world, "world");
		Objects.requireNonNull(action, "action");
	}

	public static final String BREAK = "break";
	public static final String PLACE = "place";
}
