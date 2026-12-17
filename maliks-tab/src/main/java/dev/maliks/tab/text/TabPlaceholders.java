package dev.maliks.tab.text;

import java.util.Map;

/**
 * Percent-style placeholder substitution for header and footer frames.
 *
 * <p>
 * Substitution happens before MiniMessage parsing so a placeholder value can
 * never smuggle markup: values are escaped with MiniMessage by the caller if
 * they ever come from user input; the built-in values are plain.
 */
public final class TabPlaceholders {

	private TabPlaceholders() {
	}

	/** Replaces every {@code %key%} occurrence with its value. */
	public static String apply(String text, Map<String, String> values) {
		if (text == null || text.indexOf('%') < 0) {
			return text;
		}
		String result = text;
		for (Map.Entry<String, String> entry : values.entrySet()) {
			result = result.replace("%" + entry.getKey() + "%", entry.getValue());
		}
		return result;
	}
}
