package dev.maliks.bridge;

import dev.maliks.api.Placeholder;
import dev.maliks.bridge.config.BridgeSettings;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * {@code /bridge} administration: status, test and reload.
 */
public final class BridgeCommand implements CommandExecutor, TabCompleter {

	private final MaliksBridgePlugin plugin;

	public BridgeCommand(MaliksBridgePlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "bridge.usage");
			return true;
		}
		String sub = args[0].toLowerCase(Locale.ROOT);
		switch (sub) {
			case "status" :
				status(sender);
				return true;
			case "test" :
				test(sender, args);
				return true;
			case "reload" :
				plugin.reload();
				plugin.messages().send(sender, "bridge.reloaded");
				return true;
			default :
				plugin.messages().send(sender, "bridge.usage");
				return true;
		}
	}

	private void status(CommandSender sender) {
		BridgeSettings settings = plugin.feeds().settings();
		DiscordForwarder forwarder = plugin.feeds().forwarder();
		boolean discordSrv = Bukkit.getPluginManager().getPlugin("DiscordSRV") != null;
		plugin.messages().send(sender, "bridge.status", Placeholder.of("discordsrv", yesNo(discordSrv)),
				Placeholder.of("ready", yesNo(forwarder.available())),
				Placeholder.of("channel", forwarder.channelName()),
				Placeholder.of("punishments", yesNo(settings.punishments())),
				Placeholder.of("chat", yesNo(settings.chat())));
	}

	private void test(CommandSender sender, String[] args) {
		DiscordForwarder forwarder = plugin.feeds().forwarder();
		if (!forwarder.available()) {
			plugin.messages().send(sender, "bridge.unavailable");
			return;
		}
		String text = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)) : "";
		forwarder.send("**" + sender.getName() + "** ran a MaliksBridge test" + (text.isBlank() ? "." : ": " + text));
		plugin.messages().send(sender, "bridge.test-sent");
	}

	private String yesNo(boolean value) {
		return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
				.serialize(plugin.messages().get(value ? "bridge.yes" : "bridge.no"));
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			String lower = args[0].toLowerCase(Locale.ROOT);
			return List.of("status", "test", "reload").stream().filter(option -> option.startsWith(lower)).toList();
		}
		return List.of();
	}
}
