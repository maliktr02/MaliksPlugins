package dev.maliks.moderation.filter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.moderation.config.ModerationSettings.ChatFilterSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatFilterTest {

	private static final UUID PLAYER = UUID.randomUUID();

	private final List<String> problems = new ArrayList<>();

	private ChatFilter filter(ChatFilterSettings settings) {
		return new ChatFilter(settings, problems::add);
	}

	@Test
	void blocksLiteralWordsIncludingLeetAndRepeats() {
		ChatFilter filter = filter(settings(List.of("badword"), List.of(), false, false));

		assertThat(filter.check(PLAYER, "you are a badword", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
		assertThat(filter.check(PLAYER, "you are a b4dw0rd", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
		assertThat(filter.check(PLAYER, "you are a baaaadword", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
		assertThat(filter.check(PLAYER, "this message is fine", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void shortWordsRespectWordBoundaries() {
		ChatFilter filter = filter(settings(List.of("ass"), List.of(), false, false));

		assertThat(filter.check(PLAYER, "what an ass", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
		assertThat(filter.check(PLAYER, "a classic example", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void blocksConfiguredRegularExpressions() {
		ChatFilter filter = filter(settings(List.of(), List.of("kys+"), false, false));

		assertThat(filter.check(PLAYER, "just kys", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
	}

	@Test
	void reportsInvalidExpressionsAndKeepsRunning() {
		ChatFilter filter = filter(settings(List.of("badword"), List.of("[unclosed"), false, false));

		assertThat(problems).hasSize(1);
		assertThat(problems.get(0)).contains("[unclosed");
		assertThat(filter.check(PLAYER, "badword", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_WORD);
	}

	@Test
	void blocksLinksExceptAllowedDomains() {
		ChatFilter filter = filter(settings(List.of(), List.of(), true, false));

		assertThat(filter.check(PLAYER, "see https://evil.example.org/path", 0L))
				.isEqualTo(ChatFilter.Result.BLOCKED_LINK);
		assertThat(filter.check(PLAYER, "see evil.example.org", 0L)).isEqualTo(ChatFilter.Result.BLOCKED_LINK);
		assertThat(filter.check(PLAYER, "see https://youtube.com/watch?v=abc", 0L))
				.isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "see www.youtube.com", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "version 1.21.8 is out", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void allowsLinksWhenTheCheckIsDisabled() {
		ChatFilter filter = filter(settings(List.of(), List.of(), false, false));

		assertThat(filter.check(PLAYER, "see https://evil.example.org", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void rejectsExcessiveCapitals() {
		ChatFilter filter = filter(settings(List.of(), List.of(), false, true));

		assertThat(filter.check(PLAYER, "THIS IS VERY LOUD", 0L)).isEqualTo(ChatFilter.Result.EXCESSIVE_CAPS);
		assertThat(filter.check(PLAYER, "This is Normal Text", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "OK", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void rateLimitsMessagesPerPlayer() {
		ChatFilter filter = filter(
				new ChatFilterSettings(true, List.of(), List.of(), false, List.of(), false, 8, 70, true, 5, 2, 0));

		assertThat(filter.check(PLAYER, "one", 1_000L)).isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "two", 2_000L)).isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "three", 3_000L)).isEqualTo(ChatFilter.Result.SPAM);
		assertThat(filter.check(PLAYER, "later", 8_000L)).isEqualTo(ChatFilter.Result.ALLOWED);

		UUID other = UUID.randomUUID();
		assertThat(filter.check(other, "other player", 3_000L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void forgettingAPlayerResetsTheWindow() {
		ChatFilter filter = filter(
				new ChatFilterSettings(true, List.of(), List.of(), false, List.of(), false, 8, 70, true, 60, 1, 0));

		assertThat(filter.check(PLAYER, "one", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
		assertThat(filter.check(PLAYER, "two", 0L)).isEqualTo(ChatFilter.Result.SPAM);
		filter.forget(PLAYER);
		assertThat(filter.check(PLAYER, "three", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	@Test
	void disabledFilterAllowsEverything() {
		ChatFilter filter = filter(settings(List.of("badword"), List.of("[unclosed"), true, true, false));

		assertThat(filter.check(PLAYER, "BADWORD https://evil.example.org", 0L)).isEqualTo(ChatFilter.Result.ALLOWED);
	}

	private static ChatFilterSettings settings(List<String> words, List<String> patterns, boolean links, boolean caps) {
		return settings(words, patterns, links, caps, true);
	}

	private static ChatFilterSettings settings(List<String> words, List<String> patterns, boolean links, boolean caps,
			boolean enabled) {
		return new ChatFilterSettings(enabled, words, patterns, links, List.of("youtube.com", "youtu.be", "twitch.tv"),
				caps, 8, 70, false, 5, 5, 0);
	}
}
