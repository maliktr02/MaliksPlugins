package dev.maliks.rewards.util;

import dev.maliks.rewards.config.Grant;
import java.util.Map;
import java.util.UUID;

/** Executes a granted reward (money, commands, messages). */
@FunctionalInterface
public interface GrantSink {

	/**
	 * Hands out the grant exactly once, after the claim row was inserted.
	 *
	 * @param player
	 *            recipient
	 * @param source
	 *            reward key, e.g. {@code daily}, {@code quest:miner}
	 * @param grant
	 *            what to hand out
	 * @param placeholders
	 *            values for {@code <name>} tokens in commands and messages
	 */
	void grant(UUID player, String source, Grant grant, Map<String, String> placeholders);
}
