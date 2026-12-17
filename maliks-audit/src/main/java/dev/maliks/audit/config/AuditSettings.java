package dev.maliks.audit.config;

import dev.maliks.api.audit.AuditType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/** Type-safe view over {@code config.yml}. */
public record AuditSettings(Set<AuditType> logged, int queueCapacity, int flushIntervalSeconds, int batchSize,
		int retentionDays, int purgeIntervalMinutes, int defaultLimit, int maxLimit, int blockHistoryLimit) {

	/** Config key of every type that has a {@code log.} toggle. */
	private static final AuditType[] TOGGLED = {AuditType.BLOCK_BREAK, AuditType.BLOCK_PLACE, AuditType.CHAT,
			AuditType.COMMAND, AuditType.CONTAINER, AuditType.DEATH, AuditType.SESSION, AuditType.TELEPORT,
			AuditType.GAME_MODE, AuditType.PUNISHMENT, AuditType.ECONOMY};

	/**
	 * Types that stay off until the owner turns them on (noisy or rarely wanted).
	 */
	private static final Set<AuditType> OFF_BY_DEFAULT = EnumSet.of(AuditType.CONTAINER, AuditType.GAME_MODE,
			AuditType.ECONOMY);

	public AuditSettings {
		logged = Collections
				.unmodifiableSet(logged.isEmpty() ? EnumSet.noneOf(AuditType.class) : EnumSet.copyOf(logged));
	}

	public static AuditSettings load(FileConfiguration config) {
		EnumSet<AuditType> logged = EnumSet.noneOf(AuditType.class);
		ConfigurationSection log = config.getConfigurationSection("log");
		for (AuditType type : TOGGLED) {
			boolean enabled = log == null
					? !OFF_BY_DEFAULT.contains(type)
					: log.getBoolean(key(type), !OFF_BY_DEFAULT.contains(type));
			if (enabled) {
				logged.add(type);
			}
		}
		int maxLimit = Math.max(1, Math.min(1000, config.getInt("query.max-limit", 100)));
		return new AuditSettings(logged, //
				Math.max(100, config.getInt("queue-capacity", 20000)), //
				Math.max(1, Math.min(300, config.getInt("flush-interval-seconds", 5))), //
				Math.max(1, Math.min(1000, config.getInt("batch-size", 250))), //
				Math.max(0, config.getInt("retention-days", 30)), //
				Math.max(1, Math.min(24 * 60, config.getInt("purge-interval-minutes", 60))), //
				Math.max(1, Math.min(maxLimit, config.getInt("query.default-limit", 15))), //
				maxLimit, //
				Math.max(1, Math.min(1000, config.getInt("query.block-history-limit", 15))));
	}

	/** Would an event of this type be stored? */
	public boolean logs(AuditType type) {
		return type == AuditType.CUSTOM || logged.contains(type);
	}

	/** Lower-case config and command key of the type, e.g. {@code block-break}. */
	public static String key(AuditType type) {
		return type.key().replace('_', '-');
	}

	/** Resolves a {@code /audit} type argument; {@code null} when unknown. */
	public static AuditType type(String key) {
		if (key == null) {
			return null;
		}
		String normalized = key.trim().toLowerCase(java.util.Locale.ROOT).replace('-', '_');
		return AuditType.fromKey(normalized);
	}

	/** Every type key, in configuration order; used by help and tab completion. */
	public static List<String> keys() {
		List<String> keys = new ArrayList<>();
		for (AuditType type : TOGGLED) {
			keys.add(key(type));
		}
		return keys;
	}
}
