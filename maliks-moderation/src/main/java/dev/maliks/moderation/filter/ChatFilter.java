package dev.maliks.moderation.filter;

import dev.maliks.moderation.config.ModerationSettings.ChatFilterSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Stateless word/link/caps checks plus a per-player spam window.
 *
 * <p>
 * The filter never touches the database and never blocks, so it is safe to run
 * on the chat thread. Invalid regular expressions are logged by the caller and
 * skipped here.
 */
public final class ChatFilter {

	/** Outcome of a message check. */
	public enum Result {
		ALLOWED, BLOCKED_WORD, BLOCKED_LINK, EXCESSIVE_CAPS, SPAM
	}

	private static final Pattern LINK = Pattern
			.compile("(?i)\\b(?:https?://|www\\.)?[\\w-]+(?:\\.[a-z]{2,})+(?:[/:?#]\\S*)?");
	private static final Map<Character, Character> LEET = Map.of('0', 'o', '1', 'i', '3', 'e', '4', 'a', '5', 's', '7',
			't', '@', 'a', '$', 's');
	private static final Pattern REPEATED = Pattern.compile("(.)\\1{2,}");

	private final ChatFilterSettings settings;
	private final List<Pattern> blockedPatterns;
	private final List<Pattern> shortWords;
	private final List<String> longWords;
	private final List<String> allowedDomains;
	private final Map<UUID, Deque<Long>> recentMessages = new ConcurrentHashMap<>();

	/**
	 * Builds a filter from configuration.
	 *
	 * @param settings
	 *            filter settings
	 * @param invalidPatternConsumer
	 *            receives the message of every invalid configured regex
	 */
	public ChatFilter(ChatFilterSettings settings, java.util.function.Consumer<String> invalidPatternConsumer) {
		this.settings = Objects.requireNonNull(settings, "settings");
		this.blockedPatterns = settings.blockedPatterns().stream().map(pattern -> {
			try {
				return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
			} catch (PatternSyntaxException exception) {
				invalidPatternConsumer
						.accept("Invalid chat filter pattern '" + pattern + "': " + exception.getDescription());
				return null;
			}
		}).filter(Objects::nonNull).toList();

		List<String> shortTerms = new ArrayList<>();
		List<String> longTerms = new ArrayList<>();
		for (String word : settings.blockedWords()) {
			if (word == null || word.isBlank()) {
				continue;
			}
			String normalizedWord = normalize(word);
			if (normalizedWord.isEmpty()) {
				continue;
			}
			if (normalizedWord.length() <= 4) {
				shortTerms.add(normalizedWord);
			} else {
				longTerms.add(normalizedWord);
			}
		}
		this.shortWords = shortTerms.stream().map(term -> Pattern.compile("\\b" + Pattern.quote(term) + "\\b"))
				.toList();
		this.longWords = List.copyOf(longTerms);
		this.allowedDomains = settings.allowedDomains().stream().filter(Objects::nonNull)
				.map(domain -> domain.toLowerCase(Locale.ROOT).trim()).filter(domain -> !domain.isEmpty()).toList();
	}

	/**
	 * Checks a message.
	 *
	 * @param player
	 *            sender, used for the spam window
	 * @param message
	 *            plain-text message
	 * @param now
	 *            current epoch millis
	 */
	public Result check(UUID player, String message, long now) {
		if (!settings.enabled() || message == null || message.isBlank()) {
			return Result.ALLOWED;
		}
		String normalized = normalize(message);
		if (containsBlockedWord(normalized)) {
			return Result.BLOCKED_WORD;
		}
		if (blockedPatterns.stream().anyMatch(pattern -> pattern.matcher(message).find())) {
			return Result.BLOCKED_WORD;
		}
		if (settings.blockLinks() && containsBlockedLink(message)) {
			return Result.BLOCKED_LINK;
		}
		if (settings.capsEnabled() && hasExcessiveCaps(message)) {
			return Result.EXCESSIVE_CAPS;
		}
		if (settings.spamEnabled() && isSpam(player, now)) {
			return Result.SPAM;
		}
		return Result.ALLOWED;
	}

	/** Forgets the spam window of a player (called on quit). */
	public void forget(UUID player) {
		recentMessages.remove(player);
	}

	/** Forgets every spam window (called on reload). */
	public void clear() {
		recentMessages.clear();
	}

	private boolean containsBlockedWord(String normalizedMessage) {
		for (Pattern pattern : shortWords) {
			if (pattern.matcher(normalizedMessage).find()) {
				return true;
			}
		}
		for (String word : longWords) {
			if (normalizedMessage.contains(word)) {
				return true;
			}
		}
		return false;
	}

	private boolean containsBlockedLink(String message) {
		var matcher = LINK.matcher(message);
		while (matcher.find()) {
			if (!allowedHost(matcher.group())) {
				return true;
			}
		}
		return false;
	}

	private boolean allowedHost(String link) {
		String host = link.toLowerCase(Locale.ROOT).replaceFirst("^https?://", "").replaceFirst("^www\\.", "");
		int cut = host.length();
		for (char stop : new char[]{'/', ':', '?', '#'}) {
			int index = host.indexOf(stop);
			if (index >= 0 && index < cut) {
				cut = index;
			}
		}
		host = host.substring(0, cut);
		if (host.isEmpty()) {
			return false;
		}
		for (String normalizedDomain : allowedDomains) {
			if (host.equals(normalizedDomain) || host.endsWith("." + normalizedDomain)) {
				return true;
			}
		}
		return false;
	}

	private boolean hasExcessiveCaps(String message) {
		int letters = 0;
		int upper = 0;
		for (int index = 0; index < message.length(); index++) {
			char character = message.charAt(index);
			if (Character.isLetter(character)) {
				letters++;
				if (Character.isUpperCase(character)) {
					upper++;
				}
			}
		}
		if (letters < settings.capsMinLength()) {
			return false;
		}
		return upper * 100.0 / letters > settings.capsMaxPercent();
	}

	private boolean isSpam(UUID player, long now) {
		Deque<Long> window = recentMessages.computeIfAbsent(player, ignored -> new ArrayDeque<>());
		long cutoff = now - settings.spamWindowSeconds() * 1000L;
		synchronized (window) {
			while (!window.isEmpty() && window.peekFirst() <= cutoff) {
				window.pollFirst();
			}
			if (window.size() >= settings.spamMaxMessages()) {
				return true;
			}
			window.addLast(now);
		}
		return false;
	}

	/** Lower-cases, maps common leet characters and collapses long repeats. */
	private static String normalize(String input) {
		StringBuilder builder = new StringBuilder(input.length());
		for (int index = 0; index < input.length(); index++) {
			char character = Character.toLowerCase(input.charAt(index));
			builder.append(LEET.getOrDefault(character, character));
		}
		return REPEATED.matcher(builder).replaceAll("$1");
	}
}
