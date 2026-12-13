package dev.maliks.moderation.command;

import dev.maliks.moderation.config.ModerationSettings;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Shared helpers for the punishment commands.
 *
 * <p>
 * Target names are resolved from online players and the server's player cache
 * only. The cache is filled on first join, which keeps every command free of
 * blocking web lookups on the main thread.
 */
public final class CommandSupport {

	/** UUID stored as the actor of console and automatic actions. */
	public static final UUID CONSOLE = new UUID(0L, 0L);

	private CommandSupport() {
	}

	/** UUID of the sender, or {@link #CONSOLE} for the console. */
	public static UUID actorUuid(CommandSender sender) {
		return sender instanceof Player player ? player.getUniqueId() : CONSOLE;
	}

	/** Display name of the sender, or {@code Console}. */
	public static String actorName(CommandSender sender) {
		return sender instanceof Player player ? player.getName() : "Console";
	}

	/**
	 * Resolves a player name or UUID.
	 *
	 * @return the resolved target, or empty when the player is neither online nor
	 *         known to the server
	 */
	public static Optional<Target> resolveTarget(String input) {
		if (input == null || input.isBlank()) {
			return Optional.empty();
		}
		Player online = Bukkit.getPlayerExact(input);
		if (online != null) {
			return Optional.of(new Target(online.getUniqueId(), online.getName()));
		}
		OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(input);
		if (cached != null && cached.getName() != null) {
			return Optional.of(new Target(cached.getUniqueId(), cached.getName()));
		}
		try {
			UUID uuid = UUID.fromString(input);
			OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
			String name = player.getName();
			if (name != null) {
				return Optional.of(new Target(uuid, name));
			}
		} catch (IllegalArgumentException ignored) {
			// not a UUID, fall through
		}
		return Optional.empty();
	}

	/** Builds the reason from the remaining arguments, truncated to the limit. */
	public static String reason(String[] args, int from, ModerationSettings settings) {
		StringBuilder builder = new StringBuilder();
		for (int index = from; index < args.length; index++) {
			if (builder.length() > 0) {
				builder.append(' ');
			}
			builder.append(args[index]);
		}
		String reason = builder.toString().trim();
		if (reason.isEmpty()) {
			return settings.defaultReason();
		}
		int limit = settings.maxReasonLength();
		return reason.length() <= limit ? reason : reason.substring(0, limit);
	}

	/**
	 * Parses an optional numeric argument, e.g. the limit of {@code /history}.
	 *
	 * @return the value clamped to {@code [1, max]}, or {@code fallback} when the
	 *         argument is absent or invalid
	 */
	public static int parseLimit(String[] args, int index, int fallback, int max) {
		if (args.length <= index) {
			return fallback;
		}
		try {
			return Math.max(1, Math.min(max, Integer.parseInt(args[index])));
		} catch (NumberFormatException exception) {
			return fallback;
		}
	}

	/** Resolved player identity. */
	public record Target(UUID uuid, String name) {
	}

	/** Completes online player names that start with the given prefix. */
	public static List<String> completePlayers(String prefix) {
		String lowered = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
		return Bukkit.getOnlinePlayers().stream().map(Player::getName)
				.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lowered)).sorted().toList();
	}

	/**
	 * Parses a punishment id such as {@code 42} or {@code #42}.
	 *
	 * @return the id, or {@code null} when the input is not a positive number
	 */
	public static Long parseId(String input) {
		if (input == null) {
			return null;
		}
		String normalized = input.startsWith("#") ? input.substring(1) : input;
		try {
			long id = Long.parseLong(normalized);
			return id > 0 ? id : null;
		} catch (NumberFormatException exception) {
			return null;
		}
	}
}
