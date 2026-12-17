package dev.maliks.chat.mention;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts {@code @Name} mention tokens from a chat line.
 *
 * <p>
 * Names are matched against the online player list by the caller; this class
 * only finds the tokens. A token ends at the first character that cannot be
 * part of a Minecraft name, so {@code @Notch.} still mentions {@code Notch}.
 */
public final class MentionScanner {

	private static final Pattern TOKEN = Pattern.compile("@([A-Za-z0-9_]{3,16})(?![A-Za-z0-9_])");

	private MentionScanner() {
	}

	/** Mentioned names in first-seen order, lower case, deduplicated. */
	public static List<String> names(String text) {
		Set<String> names = new LinkedHashSet<>();
		if (text == null || text.indexOf('@') < 0) {
			return List.of();
		}
		Matcher matcher = TOKEN.matcher(text);
		while (matcher.find()) {
			names.add(matcher.group(1).toLowerCase(Locale.ROOT));
		}
		return List.copyOf(names);
	}
}
