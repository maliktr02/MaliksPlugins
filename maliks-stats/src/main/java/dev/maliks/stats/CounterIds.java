package dev.maliks.stats;

import java.util.Locale;

/**
 * Counter id helpers.
 *
 * <p>
 * A counter id is {@code prefix.NAME}, for example {@code block.STONE},
 * {@code kill.ZOMBIE} or a plain name like {@code playtime-seconds}. Ids are
 * free-form so any module can invent one; these helpers keep the suite's own
 * ids consistent and turn them into readable labels.
 */
public final class CounterIds {

	/** Lifetime seconds spent online; AFK-paused seconds are excluded. */
	public static final String PLAYTIME = "playtime-seconds";
	/** One per player death. */
	public static final String DEATH = "death";
	/** One per join. */
	public static final String JOIN = "join";

	private CounterIds() {
	}

	/** {@code block} + {@code STONE} → {@code block.STONE}. */
	public static String of(String prefix, String name) {
		return prefix + "." + name.toUpperCase(Locale.ROOT);
	}

	/** True when the id carries a {@code prefix.NAME} shape. */
	public static boolean isQualified(String id) {
		int dot = id.indexOf('.');
		return dot > 0 && dot < id.length() - 1;
	}

	/**
	 * Human label for a counter id: {@code block.STONE} becomes
	 * {@code Blocks (Stone)}, {@code playtime-seconds} becomes
	 * {@code Playtime seconds}. Material and entity lookups are best effort.
	 */
	public static String display(String id) {
		if (!isQualified(id)) {
			return spaced(id);
		}
		String prefix = id.substring(0, id.indexOf('.')).toLowerCase(Locale.ROOT);
		String name = id.substring(id.indexOf('.') + 1);
		return label(prefix) + " (" + titleCase(spaced(name.toLowerCase(Locale.ROOT))) + ")";
	}

	/**
	 * Compact duration for playtime-style counters: {@code 12d 4h}, {@code 4h 32m},
	 * {@code 7m} or {@code 45s}.
	 */
	public static String formatDuration(long seconds) {
		if (seconds < 60) {
			return seconds + "s";
		}
		long days = seconds / 86400;
		long hours = seconds % 86400 / 3600;
		long minutes = seconds % 3600 / 60;
		if (days > 0) {
			return days + "d " + hours + "h";
		}
		if (hours > 0) {
			return hours + "h " + minutes + "m";
		}
		return minutes + "m";
	}

	/** True when the counter counts seconds and should render as a duration. */
	public static boolean isDuration(String id) {
		return id.endsWith("-seconds") || id.equals("playtime");
	}

	private static String label(String prefix) {
		return switch (prefix) {
			case "block" -> "Blocks";
			case "place" -> "Placed";
			case "kill" -> "Kills";
			case "craft" -> "Crafted";
			case "fish" -> "Fished";
			default -> titleCase(prefix);
		};
	}

	private static String spaced(String value) {
		return value.replace('-', ' ').replace('_', ' ');
	}

	private static String titleCase(String value) {
		if (value.isEmpty()) {
			return value;
		}
		StringBuilder out = new StringBuilder(value.length());
		boolean start = true;
		for (char c : value.toCharArray()) {
			if (c == ' ') {
				start = true;
				out.append(c);
			} else if (start) {
				out.append(Character.toUpperCase(c));
				start = false;
			} else {
				out.append(c);
			}
		}
		return out.toString();
	}
}
