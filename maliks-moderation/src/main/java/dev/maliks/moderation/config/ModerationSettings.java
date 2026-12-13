package dev.maliks.moderation.config;

import java.util.List;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * MaliksModeration configuration.
 *
 * @param defaultReason
 *            reason used when staff do not provide one
 * @param maxReasonLength
 *            hard limit for a stored reason
 * @param serverName
 *            name stored with every punishment, e.g. {@code survival}
 * @param kickOnBan
 *            disconnect an online player immediately after a ban
 * @param notifyStaff
 *            inform holders of {@code maliks.mod.notify}
 * @param chatFilter
 *            chat filter settings
 */
public record ModerationSettings(String defaultReason, int maxReasonLength, String serverName, boolean kickOnBan,
		boolean notifyStaff, ChatFilterSettings chatFilter) {

	public static ModerationSettings load(FileConfiguration config) {
		ChatFilterSettings chatFilter = new ChatFilterSettings(config.getBoolean("chat-filter.enabled", true),
				List.copyOf(config.getStringList("chat-filter.blocked-words")),
				List.copyOf(config.getStringList("chat-filter.blocked-patterns")),
				config.getBoolean("chat-filter.block-links", true),
				List.copyOf(config.getStringList("chat-filter.allowed-domains")),
				config.getBoolean("chat-filter.caps.enabled", true),
				Math.max(3, config.getInt("chat-filter.caps.min-length", 8)),
				Math.max(0, Math.min(100, config.getInt("chat-filter.caps.max-percent", 70))),
				config.getBoolean("chat-filter.spam.enabled", true),
				Math.max(1, config.getInt("chat-filter.spam.window-seconds", 5)),
				Math.max(1, config.getInt("chat-filter.spam.max-messages", 5)),
				Math.max(0, config.getInt("chat-filter.spam.auto-mute-seconds", 0)));

		return new ModerationSettings(config.getString("punishment.default-reason", "No reason given"),
				Math.max(3, Math.min(1000, config.getInt("punishment.max-reason-length", 200))),
				config.getString("server-name", "server"), config.getBoolean("punishment.kick-on-ban", true),
				config.getBoolean("punishment.notify-staff", true), chatFilter);
	}

	/**
	 * Chat filter settings.
	 *
	 * @param enabled
	 *            run the filter at all
	 * @param blockedWords
	 *            literal words matched case-insensitively
	 * @param blockedPatterns
	 *            regular expressions matched case-insensitively
	 * @param blockLinks
	 *            reject messages containing a URL
	 * @param allowedDomains
	 *            domains that stay allowed while links are blocked
	 * @param capsEnabled
	 *            reject messages written mostly in capitals
	 * @param capsMinLength
	 *            messages shorter than this are ignored by the caps check
	 * @param capsMaxPercent
	 *            allowed percentage of upper-case letters
	 * @param spamEnabled
	 *            rate-limit messages
	 * @param spamWindowSeconds
	 *            sliding window for the rate limit
	 * @param spamMaxMessages
	 *            messages allowed inside the window
	 * @param spamAutoMuteSeconds
	 *            auto-mute duration after spam; zero disables the auto-mute
	 */
	public record ChatFilterSettings(boolean enabled, List<String> blockedWords, List<String> blockedPatterns,
			boolean blockLinks, List<String> allowedDomains, boolean capsEnabled, int capsMinLength, int capsMaxPercent,
			boolean spamEnabled, int spamWindowSeconds, int spamMaxMessages, int spamAutoMuteSeconds) {
	}
}
