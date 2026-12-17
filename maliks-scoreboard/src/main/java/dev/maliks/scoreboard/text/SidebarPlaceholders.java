package dev.maliks.scoreboard.text;

import dev.maliks.api.stats.StatsPeriod;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Percent-style placeholder substitution for sidebar lines, plus discovery of
 * the expensive {@code %maliksstats_*%} references that must be fetched ahead
 * of time from an async thread.
 *
 * <p>
 * Substitution happens before MiniMessage parsing, exactly like in MaliksTab,
 * so a fetched value can never smuggle markup into the sidebar.
 */
public final class SidebarPlaceholders {

	private static final Pattern STATS = Pattern.compile("%maliksstats_([A-Za-z0-9._-]+)%");

	private SidebarPlaceholders() {
	}

	/**
	 * One {@code %maliksstats_...}% reference: the exact placeholder body as
	 * written, plus the counter and window it resolves to. A trailing
	 * {@code _all|day|week|month} (or the daily/weekly/monthly spelling) selects
	 * the window; anything else stays part of the counter name.
	 */
	public record StatsReference(String body, String counter, StatsPeriod period) {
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

	/** True when any frame asks for {@code %balance%}. */
	public static boolean needsBalance(Collection<String> frames) {
		for (String frame : frames) {
			if (frame != null && frame.contains("%balance%")) {
				return true;
			}
		}
		return false;
	}

	/** The Stats references in the given frames, deduplicated by body. */
	public static List<StatsReference> statsReferences(Collection<String> frames) {
		Set<StatsReference> references = new LinkedHashSet<>();
		for (String frame : frames) {
			if (frame == null || !frame.contains("%maliksstats_")) {
				continue;
			}
			Matcher matcher = STATS.matcher(frame);
			while (matcher.find()) {
				references.add(parse(matcher.group(1)));
			}
		}
		return new ArrayList<>(references);
	}

	private static StatsReference parse(String body) {
		int split = body.lastIndexOf('_');
		if (split > 0) {
			String suffix = body.substring(split + 1).toLowerCase(Locale.ROOT);
			if (suffix.matches("(all|day|daily|week|weekly|month|monthly)")) {
				return new StatsReference(body, body.substring(0, split), StatsPeriod.parse(suffix));
			}
		}
		return new StatsReference(body, body, StatsPeriod.ALL);
	}
}
