package dev.maliks.rewards.config;

import dev.maliks.rewards.period.PeriodType;
import java.util.List;

/**
 * A reward unlocked by conditions such as playtime, permission or balance.
 *
 * @param id
 *            config key, lower case
 * @param trigger
 *            join or manual
 * @param period
 *            how often it can be claimed
 * @param permission
 *            optional permission node, empty for everyone
 * @param conditions
 *            requirements evaluated when claiming
 * @param grant
 *            what is handed out
 */
public record ConditionalReward(String id, Trigger trigger, PeriodType period, String permission,
		List<Condition> conditions, Grant grant) {

	public ConditionalReward {
		conditions = List.copyOf(conditions == null ? List.of() : conditions);
		permission = permission == null ? "" : permission.trim();
	}
}
