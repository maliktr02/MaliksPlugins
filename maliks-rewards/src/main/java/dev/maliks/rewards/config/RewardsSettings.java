package dev.maliks.rewards.config;

import dev.maliks.rewards.period.PeriodType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/** Type-safe view over {@code config.yml}. */
public record RewardsSettings(ZoneId zone, boolean autoClaimOnJoin, long joinDelayTicks, DailyConfig daily,
		Map<String, ConditionalReward> conditional, boolean questAutoClaim, Map<String, QuestDefinition> quests,
		Map<String, CodeDefinition> codes) {

	public RewardsSettings {
		conditional = Collections.unmodifiableMap(new LinkedHashMap<>(conditional));
		quests = Collections.unmodifiableMap(new LinkedHashMap<>(quests));
		codes = Collections.unmodifiableMap(new LinkedHashMap<>(codes));
	}

	public static RewardsSettings load(FileConfiguration config) {
		String zoneName = config.getString("time-zone", "UTC");
		ZoneId zone;
		try {
			zone = ZoneId.of(zoneName == null || zoneName.isBlank() ? "UTC" : zoneName.trim());
		} catch (RuntimeException exception) {
			zone = ZoneId.of("UTC");
		}
		boolean autoClaim = config.getBoolean("auto-claim-on-join", true);
		long joinDelay = Math.max(0, config.getLong("join-delay-ticks", 20));

		ConfigurationSection dailySection = config.getConfigurationSection("daily");
		DailyConfig daily = new DailyConfig(dailySection == null || dailySection.getBoolean("enabled", true),
				Math.max(0, Math.min(23, config.getInt("daily.reset-hour", 0))),
				config.getString("daily.permission", ""), GrantParser.parse(dailySection), parseTiers(config));

		Map<String, ConditionalReward> conditional = parseConditional(config.getConfigurationSection("conditional"));
		Map<String, QuestDefinition> quests = parseQuests(config.getConfigurationSection("quests.entries"));
		boolean questAutoClaim = config.getBoolean("quests.auto-claim", false);
		Map<String, CodeDefinition> codes = parseCodes(config.getConfigurationSection("codes"));

		return new RewardsSettings(zone, autoClaim, joinDelay, daily, conditional, questAutoClaim, quests, codes);
	}

	private static List<StreakTier> parseTiers(FileConfiguration config) {
		List<StreakTier> tiers = new ArrayList<>();
		for (Map<?, ?> map : config.getMapList("daily.streak-tiers")) {
			Object rawStreak = map.get("streak");
			int streak = rawStreak instanceof Number number
					? number.intValue()
					: parseInt(rawStreak == null ? null : rawStreak.toString(), 0);
			if (streak <= 0) {
				continue;
			}
			tiers.add(new StreakTier(streak, grantFromMap(map)));
		}
		tiers.sort(Comparator.comparingInt(StreakTier::streak));
		return tiers;
	}

	private static Map<String, ConditionalReward> parseConditional(ConfigurationSection section) {
		Map<String, ConditionalReward> rewards = new LinkedHashMap<>();
		if (section == null) {
			return rewards;
		}
		for (String rawKey : section.getKeys(false)) {
			ConfigurationSection entry = section.getConfigurationSection(rawKey);
			if (entry == null) {
				continue;
			}
			String id = rawKey.toLowerCase(Locale.ROOT);
			List<Condition> conditions = new ArrayList<>();
			for (Map<?, ?> map : entry.getMapList("conditions")) {
				Object type = map.get("type");
				Object value = map.get("value");
				if (type != null && value != null) {
					conditions.add(
							new Condition(type.toString().trim().toLowerCase(Locale.ROOT), value.toString().trim()));
				}
			}
			rewards.put(id,
					new ConditionalReward(id, Trigger.parse(entry.getString("trigger"), Trigger.MANUAL),
							PeriodType.parse(entry.getString("period"), PeriodType.ONCE),
							entry.getString("permission", ""), conditions, GrantParser.parse(entry)));
		}
		return rewards;
	}

	private static Map<String, QuestDefinition> parseQuests(ConfigurationSection section) {
		Map<String, QuestDefinition> quests = new LinkedHashMap<>();
		if (section == null) {
			return quests;
		}
		for (String rawKey : section.getKeys(false)) {
			ConfigurationSection entry = section.getConfigurationSection(rawKey);
			if (entry == null) {
				continue;
			}
			String objective = entry.getString("objective", "");
			if (objective.isBlank()) {
				continue;
			}
			String id = rawKey.toLowerCase(Locale.ROOT);
			quests.put(id,
					new QuestDefinition(id, objective, entry.getLong("target", 1),
							PeriodType.parse(entry.getString("period"), PeriodType.DAILY),
							entry.getString("permission", ""), GrantParser.parse(entry)));
		}
		return quests;
	}

	private static Map<String, CodeDefinition> parseCodes(ConfigurationSection section) {
		Map<String, CodeDefinition> codes = new LinkedHashMap<>();
		if (section == null) {
			return codes;
		}
		for (String rawKey : section.getKeys(false)) {
			ConfigurationSection entry = section.getConfigurationSection(rawKey);
			if (entry == null) {
				continue;
			}
			String code = rawKey.trim().toUpperCase(Locale.ROOT);
			if (code.isEmpty()) {
				continue;
			}
			Instant expires = parseInstant(entry.getString("expires", ""));
			codes.put(code, new CodeDefinition(code, Math.max(0, entry.getInt("max-uses", 0)), expires,
					entry.getString("permission", ""), GrantParser.parse(entry)));
		}
		return codes;
	}

	private static Grant grantFromMap(Map<?, ?> map) {
		Object rawMoney = map.get("money");
		BigDecimal money;
		try {
			money = rawMoney == null ? BigDecimal.ZERO : new BigDecimal(rawMoney.toString().trim());
		} catch (NumberFormatException exception) {
			money = BigDecimal.ZERO;
		}
		return new Grant(money, strings(map.get("commands")), strings(map.get("messages")));
	}

	private static List<String> strings(Object raw) {
		if (!(raw instanceof List<?> list)) {
			return List.of();
		}
		List<String> values = new ArrayList<>();
		for (Object element : list) {
			if (element != null) {
				values.add(element.toString());
			}
		}
		return values;
	}

	private static Instant parseInstant(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return Instant.parse(raw.trim());
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private static int parseInt(String raw, int fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(raw.trim());
		} catch (NumberFormatException exception) {
			return fallback;
		}
	}
}
