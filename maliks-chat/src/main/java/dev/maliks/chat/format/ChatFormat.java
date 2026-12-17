package dev.maliks.chat.format;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * Renders one chat line from a MiniMessage format.
 *
 * <p>
 * The tags {@code <prefix>}, {@code <suffix>}, {@code <player>},
 * {@code <channel>} and {@code <message>} are available. Prefix and suffix come
 * from server-side configuration (MaliksPerms), so they are resolved as
 * components and their MiniMessage tags do work; the player name and the
 * message body are always inserted as plain text, so a player can never spoof
 * colors or tags through chat.
 */
public final class ChatFormat {

	private ChatFormat() {
	}

	/** Renders the format into the line other players see. */
	public static Component render(String format, Component prefix, Component suffix, String player, Component channel,
			String message) {
		return MiniMessage.miniMessage().deserialize(format,
				TagResolver.resolver("prefix", Tag.selfClosingInserting(prefix)),
				TagResolver.resolver("suffix", Tag.selfClosingInserting(suffix)),
				TagResolver.resolver("player", Tag.selfClosingInserting(Component.text(player))),
				TagResolver.resolver("channel", Tag.selfClosingInserting(channel)),
				TagResolver.resolver("message", Tag.selfClosingInserting(Component.text(message))));
	}
}
