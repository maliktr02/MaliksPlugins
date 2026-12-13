package dev.maliks.ac.check;

import org.bukkit.util.BoundingBox;

/** Distance helpers for the reach check. */
public final class ReachCheck {

	private ReachCheck() {
	}

	/** Distance from a point to the closest point of a bounding box. */
	public static double distance(double x, double y, double z, BoundingBox box) {
		double dx = x - clamp(x, box.getMinX(), box.getMaxX());
		double dy = y - clamp(y, box.getMinY(), box.getMaxY());
		double dz = z - clamp(z, box.getMinZ(), box.getMaxZ());
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/**
	 * Ping allowance added to the configured reach.
	 *
	 * @param pingMs
	 *            player ping in milliseconds
	 * @param perMs
	 *            blocks granted per millisecond
	 * @param max
	 *            upper bound
	 */
	public static double pingTolerance(int pingMs, double perMs, double max) {
		return Math.min(Math.max(0.0, max), Math.max(0, pingMs) * Math.max(0.0, perMs));
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
