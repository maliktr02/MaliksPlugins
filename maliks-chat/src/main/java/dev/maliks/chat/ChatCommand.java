package dev.maliks.chat;

import dev.maliks.api.Placeholder;
import dev.maliks.chat.config.ChatSettings.Channel;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** {@code /chat <channel>|list|reload}. */
public final class ChatCommand implements CommandExecutor, TabCompleter {

	private final MaliksChatPlugin plugin;

	public ChatCommand(MaliksChatPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "chat.usage");
			return true;
		}
		return switch (args[0].toLowerCase(Locale.ROOT)) {
			case "list" -> {
				list(sender);
				yield true;
			}
			case "reload" -> {
				if (!sender.hasPermission("maliks.chat.admin")) {
					plugin.messages().send(sender, "chat.no-permission", Placeholder.of("channel", "reload"));
					yield true;
				}
				plugin.reload();
				plugin.messages().send(sender, "chat.reloaded");
				yield true;
			}
			default -> {
				if (!(sender instanceof Player player)) {
					plugin.messages().send(sender, "chat.player-only");
					yield true;
				}
				join(player, args[0]);
				yield true;
			}
		};
	}

	private void join(Player player, String requested) {
		Channel channel = plugin.settings().channel(requested).orElse(null);
		if (channel == null) {
			plugin.messages().send(player, "chat.unknown", Placeholder.of("channel", requested));
			return;
		}
		if (!player.hasPermission(channel.permission())) {
			plugin.messages().send(player, "chat.no-permission", Placeholder.of("channel", channel.plainDisplay()));
			return;
		}
		plugin.joinChannel(player.getUniqueId(), channel.id());
		plugin.messages().send(player, "chat.switched", Placeholder.of("channel", channel.plainDisplay()));
	}

	private void list(CommandSender sender) {
		plugin.messages().send(sender, "chat.list-header");
		String active = sender instanceof Player player ? plugin.channelOf(player.getUniqueId()).id() : null;
		for (Channel channel : plugin.settings().channels().values()) {
			String state = channel.id().equals(active)
					? "chat.state-current"
					: sender.hasPermission(channel.permission()) ? "chat.state-joined" : "chat.state-locked";
			plugin.messages().send(sender, "chat.list-entry", Placeholder.of("channel", channel.plainDisplay()),
					Placeholder.of("state", plain(plugin.messages().get(sender, state))));
		}
	}

	private String plain(net.kyori.adventure.text.Component component) {
		return PlainTextComponentSerializer.plainText().serialize(component);
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length != 1) {
			return List.of();
		}
		String prefix = args[0].toLowerCase(Locale.ROOT);
		List<String> options = new java.util.ArrayList<>(plugin.settings().channels().keySet());
		options.add("list");
		if (sender.hasPermission("maliks.chat.admin")) {
			options.add("reload");
		}
		return options.stream().filter(option -> option.startsWith(prefix)).sorted().toList();
	}
}
