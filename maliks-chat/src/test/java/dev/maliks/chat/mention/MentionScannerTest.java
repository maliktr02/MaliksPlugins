package dev.maliks.chat.mention;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class MentionScannerTest {

	@Test
	void extractsDistinctNamesInOrder() {
		assertThat(MentionScanner.names("hey @Notch and @notch and @Alex!")).containsExactly("notch", "alex");
	}

	@Test
	void tokenEndsAtFirstNonNameCharacter() {
		assertThat(MentionScanner.names("@Notch.")).containsExactly("notch");
		assertThat(MentionScanner.names("@Notch,are you ok")).containsExactly("notch");
	}

	@Test
	void tooShortOrTooLongTokensAreIgnored() {
		assertThat(MentionScanner.names("@no @waytoolongnameforminecraft1234")).isEmpty();
	}

	@Test
	void atWithoutNameOrNullTextYieldsNothing() {
		assertThat(MentionScanner.names("mail me at @")).isEmpty();
		assertThat(MentionScanner.names(null)).isEmpty();
	}
}
