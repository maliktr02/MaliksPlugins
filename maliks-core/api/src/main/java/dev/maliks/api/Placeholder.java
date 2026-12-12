package dev.maliks.api;

import java.util.Objects;

/**
 * Safe placeholder used in MiniMessage templates.
 *
 * <p>
 * The value is always inserted as plain text; user input such as player names
 * is never interpreted as a MiniMessage tag.
 */
public record Placeholder(String key, String value) {

	public Placeholder {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(value, "value");
	}

	public static Placeholder of(String key, Object value) {
		return new Placeholder(key, String.valueOf(value));
	}
}
