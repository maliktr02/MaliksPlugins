package dev.maliks.npc;

import java.util.Locale;

/**
 * One stored NPC.
 *
 * @param id
 *            lower-case identifier ({@code a-z 0-9 _ -}, up to 32 chars)
 * @param name
 *            MiniMessage display name, used for the hologram
 * @param skin
 *            Mojang account name for the player head, or {@code null}
 * @param action
 *            what a click does
 * @param data
 *            action payload (command without slash, or MiniMessage text)
 * @param world
 *            world name
 * @param x
 *            block x
 * @param y
 *            block y
 * @param z
 *            block z
 * @param yaw
 *            body rotation in degrees
 */
public record NpcDefinition(String id, String name, String skin, NpcAction action, String data, String world, double x,
		double y, double z, double yaw) {

	/** Ids are lower-case {@code a-z 0-9 _ -} up to 32 characters. */
	public static boolean isValidId(String value) {
		return value != null && value.toLowerCase(Locale.ROOT).matches("[a-z0-9_-]{1,32}");
	}

	/** Normalised lower-case id. */
	public static String normalizeId(String value) {
		return value == null ? null : value.toLowerCase(Locale.ROOT);
	}
}
