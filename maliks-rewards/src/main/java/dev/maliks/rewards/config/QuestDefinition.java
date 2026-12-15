package dev.maliks.rewards.config;

import dev.maliks.rewards.period.PeriodType;

/**
 * A quest-style objective reward.
 *
 * @param id
 *            config key, lower case
 * @param objective
 *            counter key, e.g. {@code break.stone} or {@code vote}
 * @param target
 *            amount of progress required
 * @param period
 *            how often the quest can be completed and claimed
 * @param permission
 *            optional permission node, empty for everyone
 * @param grant
 *            what is handed out
 */
public record QuestDefinition(String id, String objective, long target, PeriodType period, String permission,
		Grant grant) {

	public QuestDefinition {
		objective = objective == null ? "" : objective.trim();
		target = Math.max(1, target);
		permission = permission == null ? "" : permission.trim();
	}
}
