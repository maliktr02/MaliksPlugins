package dev.maliks.jobs.config;

import java.math.BigDecimal;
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
 * Jobs are keyed by lower-case ids. A source binds a counter pattern (an exact
 * counter id or one trailing wildcard, like {@code block.*}) to XP and money
 * per increment. The XP curve is linear: level {@code N} to {@code N + 1} costs
 * {@code baseXp + growthXp * N}. Malformed entries are skipped instead of
 * failing the whole module.
 */
public final class JobsSettings {

	private static final long MIN_FLUSH_SECONDS = 5;
	private static final long MAX_FLUSH_SECONDS = 600;

	/** One counter pattern of a job. */
	public record Source(String pattern, long xp, BigDecimal money) {

		/**
		 * True when this source counts the given Stats counter; counter ids are
		 * case-insensitive.
		 */
		public boolean matches(String counter) {
			String needle = counter.toLowerCase(java.util.Locale.ROOT);
			if (pattern.endsWith("*")) {
				return needle.startsWith(pattern.substring(0, pattern.length() - 1));
			}
			return pattern.equals(needle);
		}

		/** Exact ids beat wildcards; longer wildcard prefixes beat shorter ones. */
		int specificity() {
			return pattern.endsWith("*") ? pattern.length() : Integer.MAX_VALUE;
		}
	}

	/** One configured job. */
	public record Job(String id, String display, String icon, String permission, long baseXp, long growthXp,
			int maxLevel, BigDecimal levelUpMoney, double payMultiplierPerLevel, List<Source> sources,
			Map<Integer, List<String>> bonusPermissions) {

		public Job {
			sources = List.copyOf(sources);
			bonusPermissions = Map.copyOf(bonusPermissions);
		}

		/** XP needed to climb from {@code level} to the next one. */
		public long xpToNext(int level) {
			return baseXp + growthXp * level;
		}

		/** True when the level has reached the configured cap. */
		public boolean atMax(int level) {
			return level >= maxLevel;
		}

		/** The most specific matching source, or {@code null}. */
		public Source sourceFor(String counter) {
			Source best = null;
			for (Source source : sources) {
				if (source.matches(counter) && (best == null || source.specificity() > best.specificity())) {
					best = source;
				}
			}
			return best;
		}

		/**
		 * Bonus permission nodes unlocked at or below the given level, ordered by
		 * level.
		 */
		public List<String> permissionsAt(int level) {
			List<String> unlocked = new ArrayList<>();
			bonusPermissions.entrySet().stream().filter(entry -> entry.getKey() <= level)
					.sorted(Map.Entry.comparingByKey()).forEach(entry -> unlocked.addAll(entry.getValue()));
			return List.copyOf(unlocked);
		}
	}

	private final long flushSeconds;
	private final String mirrorPrefix;
	private final Map<String, Job> jobs;

	private JobsSettings(long flushSeconds, String mirrorPrefix, Map<String, Job> jobs) {
		this.flushSeconds = flushSeconds;
		this.mirrorPrefix = mirrorPrefix;
		this.jobs = Map.copyOf(jobs);
	}

	/** Reads, validates and clamps the module configuration. */
	public static JobsSettings load(ConfigurationSection config) {
		long flush = clamp(config.getLong("flush-seconds", 30), MIN_FLUSH_SECONDS, MAX_FLUSH_SECONDS);
		String mirror = config.getString("mirror-prefix", "jobs-xp.");
		if (mirror == null || mirror.isBlank()) {
			mirror = "jobs-xp.";
		}

		ConfigurationSection curve = config.getConfigurationSection("default-curve");
		long baseXp = Math.max(1, curve == null ? 100 : curve.getLong("base-xp", 100));
		long growthXp = Math.max(0, curve == null ? 50 : curve.getLong("growth-xp", 50));
		int maxLevel = (int) clamp(curve == null ? 50 : curve.getLong("max-level", 50), 1, 1000);

		Map<String, Job> jobs = new LinkedHashMap<>();
		ConfigurationSection section = config.getConfigurationSection("jobs");
		if (section != null) {
			for (String rawId : section.getKeys(false)) {
				parseJob(section, rawId, baseXp, growthXp, maxLevel).ifPresent(job -> jobs.put(job.id(), job));
			}
		}
		return new JobsSettings(flush, mirror, jobs);
	}

	private static java.util.Optional<Job> parseJob(ConfigurationSection section, String rawId, long baseXp,
			long growthXp, int maxLevel) {
		String id = rawId.toLowerCase(Locale.ROOT);
		if (!id.matches("[a-z0-9_-]{1,32}")) {
			return java.util.Optional.empty();
		}
		ConfigurationSection job = section.getConfigurationSection(rawId);
		if (job == null) {
			return java.util.Optional.empty();
		}
		List<Source> sources = new ArrayList<>();
		for (Map<?, ?> raw : job.getMapList("sources")) {
			parseSource(raw).ifPresent(sources::add);
		}
		if (sources.isEmpty()) {
			return java.util.Optional.empty();
		}

		Map<Integer, List<String>> bonuses = new LinkedHashMap<>();
		ConfigurationSection bonusSection = job.getConfigurationSection("bonus-permissions");
		if (bonusSection != null) {
			for (String rawLevel : bonusSection.getKeys(false)) {
				try {
					int level = Integer.parseInt(rawLevel);
					if (level >= 1) {
						bonuses.put(level, List.copyOf(bonusSection.getStringList(rawLevel)));
					}
				} catch (NumberFormatException ignored) {
					// A non-numeric level key is a typo; skip the bonus only.
				}
			}
		}

		String icon = job.getString("icon", "BOOK");
		return java.util.Optional.of(new Job(id, job.getString("display", id),
				icon == null || icon.isBlank() ? "BOOK" : icon.toUpperCase(Locale.ROOT),
				job.getString("permission", ""), Math.max(1, job.getLong("base-xp", baseXp)),
				Math.max(0, job.getLong("growth-xp", growthXp)),
				(int) clamp(job.getLong("max-level", maxLevel), 1, 1000),
				BigDecimal.valueOf(job.getDouble("level-up-money", 0)),
				clamp(job.getDouble("pay-multiplier-per-level", 0), 0, 1), List.copyOf(sources), Map.copyOf(bonuses)));
	}

	private static java.util.Optional<Source> parseSource(Map<?, ?> raw) {
		Object counter = raw.get("counter");
		if (!(counter instanceof String pattern) || pattern.isBlank()) {
			return java.util.Optional.empty();
		}
		long xp = raw.get("xp") instanceof Number number ? number.longValue() : 1;
		BigDecimal money = raw.get("money") instanceof Number number
				? BigDecimal.valueOf(number.doubleValue())
				: BigDecimal.ZERO;
		if (xp <= 0) {
			return java.util.Optional.empty();
		}
		return java.util.Optional.of(new Source(pattern.toLowerCase(Locale.ROOT), xp, money));
	}

	private static long clamp(long value, long min, long max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/** Seconds between XP flushes to the database. */
	public long flushSeconds() {
		return flushSeconds;
	}

	/**
	 * Counter prefix this module mirrors job XP into; events carrying it are
	 * ignored.
	 */
	public String mirrorPrefix() {
		return mirrorPrefix;
	}

	public Map<String, Job> jobs() {
		return jobs;
	}

	public java.util.Optional<Job> job(String id) {
		return id == null
				? java.util.Optional.empty()
				: java.util.Optional.ofNullable(jobs.get(id.toLowerCase(Locale.ROOT)));
	}
}
