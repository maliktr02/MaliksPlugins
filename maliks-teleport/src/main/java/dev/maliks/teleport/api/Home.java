package dev.maliks.teleport.api;

import java.util.Objects;
import java.util.UUID;

/**
 * A saved home of one player.
 *
 * @param owner
 *            player that owns the home
 * @param name
 *            lower-case home name
 * @param world
 *            world name
 * @param x
 *            x coordinate
 * @param y
 *            y coordinate
 * @param z
 *            z coordinate
 * @param yaw
 *            yaw
 * @param pitch
 *            pitch
 */
public record Home(UUID owner, String name, String world, double x, double y, double z, float yaw, float pitch) {

	public Home {
		Objects.requireNonNull(owner, "owner");
		Objects.requireNonNull(name, "name");
		Objects.requireNonNull(world, "world");
	}
}
