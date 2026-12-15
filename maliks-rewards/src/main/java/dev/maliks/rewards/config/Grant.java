package dev.maliks.rewards.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What a reward hands out: money (through Vault), console commands and
 * MiniMessage lines.
 */
public record Grant(BigDecimal money, List<String> commands, List<String> messages) {

	public static final Grant NONE = new Grant(BigDecimal.ZERO, List.of(), List.of());

	public Grant {
		money = money == null ? BigDecimal.ZERO : money;
		commands = List.copyOf(commands == null ? List.of() : commands);
		messages = List.copyOf(messages == null ? List.of() : messages);
	}

	public boolean isEmpty() {
		return money.signum() <= 0 && commands.isEmpty() && messages.isEmpty();
	}

	/** Adds two grants: money is summed, commands and messages are appended. */
	public Grant plus(Grant other) {
		if (other == null || other.isEmpty()) {
			return this;
		}
		List<String> mergedCommands = new ArrayList<>(commands.size() + other.commands.size());
		mergedCommands.addAll(commands);
		mergedCommands.addAll(other.commands);
		List<String> mergedMessages = new ArrayList<>(messages.size() + other.messages.size());
		mergedMessages.addAll(messages);
		mergedMessages.addAll(other.messages);
		return new Grant(money.add(other.money), mergedCommands, mergedMessages);
	}

	public static Grant money(BigDecimal amount) {
		return new Grant(Objects.requireNonNull(amount, "amount"), List.of(), List.of());
	}
}
