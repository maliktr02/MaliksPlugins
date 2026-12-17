package dev.maliks.tab.config;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 *
 * <p>
 * Header and footer sections need at least one non-blank frame to be enabled.
 * Intervals are clamped to sane bounds and invalid group ids are skipped, so a
 * typo in the config degrades instead of breaking the module.
 */
public final class TabSettings {

	private static final long MIN_INTERVAL_TICKS = 20;
	private static final long MAX_INTERVAL_TICKS = 1200;

	/** One animated tab section (header or footer). */
	public record Section(boolean enabled, long intervalTicks, List<String> frames) {

		public Section {
			frames = List.copyOf(frames);
			if (frames.isEmpty()) {
				enabled = false;
			}
		}

		/** The frame that applies at the given monotonically increasing tick. */
		public String frameAt(long step) {
			return frames.get((int) Math.floorMod(step, frames.size()));
		}
	}

	/** A tab group rendered as a scoreboard team. */
	public record NameGroup(String id, String prefix, String suffix) {
	}

	private final Section header;
	private final Section footer;
	private final boolean namesEnabled;
	private final long namesRefreshTicks;
	private final List<NameGroup> groups;

	private TabSettings(Section header, Section footer, boolean namesEnabled, long namesRefreshTicks,
			List<NameGroup> groups) {
		this.header = header;
		this.footer = footer;
		this.namesEnabled = namesEnabled;
		this.namesRefreshTicks = namesRefreshTicks;
		this.groups = List.copyOf(groups);
	}

	/** Reads the module configuration. */
	public static TabSettings load(ConfigurationSection config) {
		Section header = readSection(config.getConfigurationSection("header"));
		Section footer = readSection(config.getConfigurationSection("footer"));
		ConfigurationSection names = config.getConfigurationSection("names");
		boolean namesEnabled = names == null || names.getBoolean("enabled", true);
		long refresh = clamp(names == null ? 40 : names.getLong("refresh-ticks", 40), 10, MAX_INTERVAL_TICKS);
		List<NameGroup> groups = readGroups(names == null ? null : names.getConfigurationSection("groups"));
		if (groups.isEmpty()) {
			namesEnabled = false;
		}
		return new TabSettings(header, footer, namesEnabled, refresh, groups);
	}

	/** The animated header. */
	public Section header() {
		return header;
	}

	/** The animated footer. */
	public Section footer() {
		return footer;
	}

	/** True when prefix/suffix groups are applied. */
	public boolean namesEnabled() {
		return namesEnabled;
	}

	/** Ticks between group re-checks. */
	public long namesRefreshTicks() {
		return namesRefreshTicks;
	}

	/** Configured groups in matching order. */
	public List<NameGroup> groups() {
		return groups;
	}

	/** True when nothing at all is rendered. */
	public boolean empty() {
		return !header.enabled() && !footer.enabled() && !namesEnabled;
	}

	private static Section readSection(ConfigurationSection section) {
		if (section == null || !section.getBoolean("enabled", true)) {
			return new Section(false, MIN_INTERVAL_TICKS, List.of());
		}
		List<String> frames = new ArrayList<>();
		for (String frame : section.getStringList("frames")) {
			if (frame != null && !frame.isBlank()) {
				frames.add(frame);
			}
		}
		long interval = clamp(section.getLong("interval-ticks", 120), MIN_INTERVAL_TICKS, MAX_INTERVAL_TICKS);
		return new Section(!frames.isEmpty(), interval, frames);
	}

	private static List<NameGroup> readGroups(ConfigurationSection section) {
		List<NameGroup> groups = new ArrayList<>();
		if (section == null) {
			return groups;
		}
		for (String key : section.getKeys(false)) {
			String id = key.toLowerCase(java.util.Locale.ROOT);
			if (!id.matches("[a-z0-9_-]{1,32}")) {
				continue;
			}
			ConfigurationSection group = section.getConfigurationSection(key);
			if (group == null) {
				continue;
			}
			groups.add(new NameGroup(id, group.getString("prefix", ""), group.getString("suffix", "")));
		}
		return groups;
	}

	private static long clamp(long value, long min, long max) {
		return Math.max(min, Math.min(max, value));
	}
}
