package dev.maliks.perms.config;

import java.util.Locale;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Type-safe view over {@code config.yml}.
 *
 * @param serverName
 *            value for the {@code server} permission context, or {@code null}
 * @param defaultGroup
 *            group every player implicitly belongs to
 * @param unmappedPermissions
 *            {@code bukkit}, {@code true} or {@code false}
 * @param opBypass
 *            whether server operators always pass permission checks
 * @param syncIntervalSeconds
 *            multi-server sync poll interval; {@code 0} disables polling
 */
public record PermsSettings(String serverName, String defaultGroup, String unmappedPermissions, boolean opBypass,
		int syncIntervalSeconds) {

	public static PermsSettings load(FileConfiguration config) {
		String server = blankToNull(config.getString("server-name", ""));
		if (server == null) {
			server = blankToNull(config.getString("server.name", ""));
		}
		String defaultGroup = sanitizeGroup(config.getString("default-group", "default"));
		if (defaultGroup.isEmpty()) {
			defaultGroup = "default";
		}
		String unmapped = config.getString("unmapped-permissions", "bukkit");
		unmapped = unmapped == null ? "bukkit" : unmapped.trim().toLowerCase(Locale.ROOT);
		if (!unmapped.equals("bukkit") && !unmapped.equals("true") && !unmapped.equals("false")) {
			unmapped = "bukkit";
		}
		boolean opBypass = config.getBoolean("op-bypass", true);
		int interval = Math.max(0, config.getInt("sync-interval-seconds", 10));
		return new PermsSettings(server, defaultGroup, unmapped, opBypass, interval);
	}

	/** Normalizes a group name: trimmed and lower-cased, empty when invalid. */
	public static String sanitizeGroup(String raw) {
		if (raw == null) {
			return "";
		}
		String cleaned = raw.trim().toLowerCase(Locale.ROOT);
		StringBuilder result = new StringBuilder(cleaned.length());
		for (int index = 0; index < cleaned.length(); index++) {
			char character = cleaned.charAt(index);
			if (Character.isLetterOrDigit(character) || character == '_' || character == '-' || character == '.') {
				result.append(character);
			}
		}
		return result.length() > 64 ? result.substring(0, 64) : result.toString();
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
