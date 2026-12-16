package dev.maliks.teleport.api;

import java.util.Objects;

/**
 * A server warp.
 *
 * @param name
 *            lower-case warp name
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
 * @param permission
 *            extra permission node required to use the warp, or an empty string
 */
public record Warp(String name, String world, double x, double y, double z, float yaw, float pitch, String permission) {

	public Warp {
		Objects.requireNonNull(name, "name");
		Objects.requireNonNull(world, "world");
		permission = permission == null ? "" : permission;
	}

	/** True when the player holds the extra permission required by this warp. */
	public boolean isAllowed(java.util.function.Predicate<String> permissionTester) {
		return permission.isEmpty() || permissionTester.test(permission);
	}
}
