package dev.maliks.bridge.config;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 */
public final class BridgeSettings {

	private final boolean punishments;
	private final boolean chat;
	private final String channel;
	private final String formatApplied;
	private final String formatRevoked;
	private final String formatChat;

	private BridgeSettings(boolean punishments, boolean chat, String channel, String formatApplied,
			String formatRevoked, String formatChat) {
		this.punishments = punishments;
		this.chat = chat;
		this.channel = channel;
		this.formatApplied = formatApplied;
		this.formatRevoked = formatRevoked;
		this.formatChat = formatChat;
	}

	/**
	 * Reads the module configuration; formats fall back to the shipped defaults.
	 */
	public static BridgeSettings load(ConfigurationSection config) {
		boolean punishments = config.getBoolean("discord.punishments", true);
		boolean chat = config.getBoolean("discord.chat", false);
		String channel = config.getString("discord.channel", "");
		if (channel != null && channel.isBlank()) {
			channel = null;
		}
		String applied = config.getString("formats.punishment-applied", DEFAULT_APPLIED);
		String revoked = config.getString("formats.punishment-revoked", DEFAULT_REVOKED);
		String chatFormat = config.getString("formats.chat", DEFAULT_CHAT);
		return new BridgeSettings(punishments, chat, channel,
				applied == null || applied.isBlank() ? DEFAULT_APPLIED : applied,
				revoked == null || revoked.isBlank() ? DEFAULT_REVOKED : revoked,
				chatFormat == null || chatFormat.isBlank() ? DEFAULT_CHAT : chatFormat);
	}

	private static final String DEFAULT_APPLIED = ":gavel: **{actor}** {verb} **{target}**: {reason} [{duration}]";
	private static final String DEFAULT_REVOKED = ":white_check_mark: **{actor}** revoked the {type} of **{target}**: {reason}";
	private static final String DEFAULT_CHAT = "**{player}:** {message}";

	/** True when applied and revoked punishments are forwarded to Discord. */
	public boolean punishments() {
		return punishments;
	}

	/** True when in-game chat is relayed to Discord. */
	public boolean chat() {
		return chat;
	}

	/** DiscordSRV channel name, or {@code null} for the main channel. */
	public String channel() {
		return channel;
	}

	/** Format for applied punishments. */
	public String formatApplied() {
		return formatApplied;
	}

	/** Format for revoked punishments. */
	public String formatRevoked() {
		return formatRevoked;
	}

	/** Format for relayed chat lines. */
	public String formatChat() {
		return formatChat;
	}
}
