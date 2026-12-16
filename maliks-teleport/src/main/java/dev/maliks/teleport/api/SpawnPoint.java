package dev.maliks.teleport.api;

import java.util.Objects;

/**
 * The saved spawn of one world.
 *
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
public record SpawnPoint(String world, double x, double y, double z, float yaw, float pitch) {

	public SpawnPoint {
		Objects.requireNonNull(world, "world");
	}
}
