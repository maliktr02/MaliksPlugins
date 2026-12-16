package dev.maliks.perms.engine;

import java.util.Map;
import java.util.TreeMap;

/**
 * A permission node as stored in the database.
 *
 * @param key
 *            permission node, e.g. {@code essentials.fly} or {@code group.*}
 * @param value
 *            {@code true} grants, {@code false} denies
 * @param context
 *            context restrictions ({@code world}, {@code server})
 * @param expiresAt
 *            epoch milliseconds at which the node expires; {@code 0} means
 *            never
 */
public record StoredNode(String key, boolean value, Map<String, String> context, long expiresAt) {

	public StoredNode {
		context = context == null ? Map.of() : Map.copyOf(context);
	}

	public boolean active(long now) {
		return expiresAt <= 0 || expiresAt > now;
	}

	public String contextString() {
		return ContextCodec.encode(context);
	}

	/** Sorted, canonical string form used as the database key. */
	public static final class ContextCodec {

		private ContextCodec() {
		}

		public static String encode(Map<String, String> context) {
			if (context == null || context.isEmpty()) {
				return "";
			}
			TreeMap<String, String> sorted = new TreeMap<>();
			for (Map.Entry<String, String> entry : context.entrySet()) {
				String key = sanitize(entry.getKey());
				String value = sanitize(entry.getValue());
				if (!key.isEmpty() && !value.isEmpty()) {
					sorted.put(key.toLowerCase(java.util.Locale.ROOT), value);
				}
			}
			if (sorted.isEmpty()) {
				return "";
			}
			StringBuilder builder = new StringBuilder();
			for (Map.Entry<String, String> entry : sorted.entrySet()) {
				if (!builder.isEmpty()) {
					builder.append(';');
				}
				builder.append(entry.getKey()).append('=').append(entry.getValue());
			}
			return builder.toString();
		}

		public static Map<String, String> decode(String raw) {
			if (raw == null || raw.isBlank()) {
				return Map.of();
			}
			TreeMap<String, String> result = new TreeMap<>();
			for (String part : raw.split(";")) {
				int separator = part.indexOf('=');
				if (separator <= 0 || separator == part.length() - 1) {
					continue;
				}
				result.put(part.substring(0, separator).toLowerCase(java.util.Locale.ROOT),
						part.substring(separator + 1));
			}
			return result;
		}

		private static String sanitize(String value) {
			if (value == null) {
				return "";
			}
			return value.replace(';', '_').replace('=', '_').trim();
		}
	}
}
