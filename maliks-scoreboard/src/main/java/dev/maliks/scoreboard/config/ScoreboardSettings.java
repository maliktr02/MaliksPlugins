package dev.maliks.scoreboard.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 *
 * <p>
 * A layout line is either a single MiniMessage string or a list of strings that
 * rotate on every refresh tick. Layouts are capped at the fifteen lines a
 * sidebar can show; anything shorter or empty degrades instead of failing.
 */
public final class ScoreboardSettings {

	/** The number of lines a sidebar can display. */
	public static final int MAX_LINES = 15;

	private static final long MIN_INTERVAL_TICKS = 10;
	private static final long MAX_INTERVAL_TICKS = 600;

	/** One sidebar line with one or more rotating frames. */
	public record Line(List<String> frames) {

		public Line {
			frames = List.copyOf(frames);
		}

		/** The frame that applies at the given monotonically increasing step. */
		public String frameAt(long step) {
			return frames.get((int) Math.floorMod(step, frames.size()));
		}
	}

	private final boolean enabled;
	private final String title;
	private final long refreshTicks;
	private final List<Line> defaultLayout;
	private final Map<String, List<Line>> groupLayouts;
	private final boolean truncated;

	private ScoreboardSettings(boolean enabled, String title, long refreshTicks, List<Line> defaultLayout,
			Map<String, List<Line>> groupLayouts, boolean truncated) {
		this.enabled = enabled;
		this.title = title;
		this.refreshTicks = refreshTicks;
		this.defaultLayout = List.copyOf(defaultLayout);
		this.groupLayouts = Map.copyOf(groupLayouts);
		this.truncated = truncated;
	}

	/** Reads, validates and clamps the module configuration. */
	public static ScoreboardSettings load(ConfigurationSection config) {
		boolean enabled = config.getBoolean("enabled", true);
		String title = config.getString("title", "<gray>Server");
		if (title == null || title.isBlank()) {
			title = "<gray>Server";
		}
		long refreshTicks = config.getLong("refresh-ticks", 40);
		refreshTicks = Math.max(MIN_INTERVAL_TICKS, Math.min(MAX_INTERVAL_TICKS, refreshTicks));

		ConfigurationSection layouts = config.getConfigurationSection("layouts");
		boolean[] truncated = new boolean[1];
		List<Line> defaultLayout = parseLines(layouts == null ? null : layouts.get("default"), truncated);
		Map<String, List<Line>> groupLayouts = new LinkedHashMap<>();
		ConfigurationSection groups = layouts == null ? null : layouts.getConfigurationSection("groups");
		if (groups != null) {
			for (String group : groups.getKeys(false)) {
				List<Line> lines = parseLines(groups.get(group), truncated);
				if (!lines.isEmpty()) {
					groupLayouts.put(group.toLowerCase(Locale.ROOT), lines);
				}
			}
		}
		return new ScoreboardSettings(enabled, title, refreshTicks, defaultLayout, groupLayouts, truncated[0]);
	}

	private static List<Line> parseLines(Object raw, boolean[] truncated) {
		List<Line> lines = new ArrayList<>();
		if (raw instanceof List<?> items) {
			for (Object item : items) {
				parseLine(item).ifPresent(lines::add);
			}
		}
		if (lines.size() > MAX_LINES) {
			truncated[0] = true;
			return new ArrayList<>(lines.subList(0, MAX_LINES));
		}
		return lines;
	}

	private static java.util.Optional<Line> parseLine(Object raw) {
		if (raw instanceof String text) {
			return text.isBlank() ? java.util.Optional.empty() : java.util.Optional.of(new Line(List.of(text)));
		}
		if (raw instanceof List<?> frames) {
			List<String> kept = new ArrayList<>();
			for (Object frame : frames) {
				if (frame instanceof String text && !text.isBlank()) {
					kept.add(text);
				}
			}
			return kept.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(new Line(kept));
		}
		return java.util.Optional.empty();
	}

	/** The layout for a primary group, falling back to the default one. */
	public List<Line> layoutFor(String group) {
		List<Line> lines = group == null ? null : groupLayouts.get(group.toLowerCase(Locale.ROOT));
		return lines == null ? defaultLayout : lines;
	}

	public boolean enabled() {
		return enabled;
	}

	public String title() {
		return title;
	}

	public long refreshTicks() {
		return refreshTicks;
	}

	public List<Line> defaultLayout() {
		return defaultLayout;
	}

	public Map<String, List<Line>> groupLayouts() {
		return groupLayouts;
	}

	/** True when a configured layout exceeded {@link #MAX_LINES} lines. */
	public boolean truncated() {
		return truncated;
	}
}
