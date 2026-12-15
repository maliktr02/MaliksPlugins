package dev.maliks.rewards.config;

import java.math.BigDecimal;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/** Reads a {@link Grant} from a configuration section. */
public final class GrantParser {

	private GrantParser() {
	}

	public static Grant parse(ConfigurationSection section) {
		if (section == null) {
			return Grant.NONE;
		}
		BigDecimal money;
		String rawMoney = section.getString("money", "0");
		try {
			money = new BigDecimal(rawMoney == null || rawMoney.isBlank() ? "0" : rawMoney.trim());
		} catch (NumberFormatException exception) {
			money = BigDecimal.ZERO;
		}
		List<String> commands = section.getStringList("commands");
		List<String> messages = section.getStringList("messages");
		return new Grant(money, commands, messages);
	}
}
