package dev.maliks.api.perms;

import java.util.Map;

/**
 * Context in which a permission is checked.
 *
 * <p>
 * A permission node may restrict itself to a world or to a server name. An
 * empty context matches every node.
 *
 * @param world
 *            world name, or {@code null} when not world-specific
 * @param server
 *            server name (see {@code server-name} in MaliksPerms config), or
 *            {@code null} when not server-specific
 */
public record PermissionContext(String world, String server) {

	/** Context that matches every node. */
	public static final PermissionContext EMPTY = new PermissionContext(null, null);

	public PermissionContext {
		world = normalize(world);
		server = normalize(server);
	}

	/** Context for a world, inheriting the server name from {@code base}. */
	public static PermissionContext ofWorld(String world, PermissionContext base) {
		return new PermissionContext(world, base == null ? null : base.server());
	}

	/** Does the given node context match this check context? */
	public boolean matches(Map<String, String> required) {
		if (required == null || required.isEmpty()) {
			return true;
		}
		for (Map.Entry<String, String> entry : required.entrySet()) {
			String key = entry.getKey();
			String expected = entry.getValue();
			if (expected == null || expected.isBlank()) {
				continue;
			}
			String actual = switch (key.toLowerCase(java.util.Locale.ROOT)) {
				case "world" -> world;
				case "server" -> server;
				default -> null;
			};
			if (actual == null || !actual.equalsIgnoreCase(expected)) {
				return false;
			}
		}
		return true;
	}

	private static String normalize(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
