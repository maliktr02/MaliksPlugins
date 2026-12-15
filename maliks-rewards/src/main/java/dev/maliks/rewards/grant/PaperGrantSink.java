package dev.maliks.rewards.grant;

import dev.maliks.rewards.MaliksRewardsPlugin;
import dev.maliks.rewards.config.Grant;
import dev.maliks.rewards.util.GrantSink;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Executes a grant on the main thread: Vault deposit, console commands,
 * messages.
 */
public final class PaperGrantSink implements GrantSink {

	private final MaliksRewardsPlugin plugin;

	public PaperGrantSink(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public void grant(UUID player, String source, Grant grant, Map<String, String> placeholders) {
		if (grant == null || grant.isEmpty()) {
			return;
		}
		plugin.scheduler().runSync(() -> apply(player, source, grant, placeholders));
	}

	private void apply(UUID playerId, String source, Grant grant, Map<String, String> placeholders) {
		Player online = Bukkit.getPlayer(playerId);
		OfflinePlayer offline = online != null ? online : Bukkit.getOfflinePlayer(playerId);
		String name = offline.getName() == null ? playerId.toString() : offline.getName();
		Map<String, String> values = new HashMap<>();
		if (placeholders != null) {
			values.putAll(placeholders);
		}
		values.put("player", name);
		values.put("uuid", playerId.toString());
		values.putIfAbsent("period", "");

		if (grant.money().signum() > 0) {
			if (!plugin.economy().deposit(playerId, grant.money())) {
				plugin.getLogger().warning("Could not pay " + grant.money() + " for reward '" + source + "' to " + name
						+ ": no Vault economy provider accepted the deposit.");
			}
		}
		for (String command : grant.commands()) {
			String rendered = render(command, values);
			if (!rendered.isBlank()) {
				Bukkit.dispatchCommand(Bukkit.getConsoleSender(), rendered);
			}
		}
		if (online != null) {
			for (String message : grant.messages()) {
				online.sendMessage(plugin.messages().parse(render(message, values)));
			}
		}
	}

	private static String render(String template, Map<String, String> values) {
		String result = template;
		for (Map.Entry<String, String> entry : values.entrySet()) {
			result = result.replace("<" + entry.getKey() + ">", entry.getValue());
		}
		return result;
	}
}
