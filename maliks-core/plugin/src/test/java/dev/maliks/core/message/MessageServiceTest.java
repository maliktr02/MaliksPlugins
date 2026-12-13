package dev.maliks.core.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessageServiceTest {

	private static final Pattern TAG = Pattern.compile("<[a-zA-Z0-9_]+>");

	@Test
	void listsThirtyOneUniqueLocales() {
		assertThat(MessageService.SUPPORTED).hasSize(31).doesNotHaveDuplicates();
		assertThat(MessageService.SUPPORTED).startsWith("en_us").contains("tr_tr", "zh_cn", "he_il");
	}

	@Test
	void normalizesLanguageOnlyAndRegionalTags() {
		assertThat(MessageService.normalize(null)).isEqualTo("en_us");
		assertThat(MessageService.normalize(" ")).isEqualTo("en_us");
		assertThat(MessageService.normalize("en")).isEqualTo("en_us");
		assertThat(MessageService.normalize("EN_us")).isEqualTo("en_us");
		assertThat(MessageService.normalize("tr")).isEqualTo("tr_tr");
		assertThat(MessageService.normalize("pt-BR")).isEqualTo("pt_br");
		assertThat(MessageService.normalize("zh_hans_cn")).isEqualTo("zh_cn");
		assertThat(MessageService.normalize("nb")).isEqualTo("no_no");
		assertThat(MessageService.normalize("nn_no")).isEqualTo("no_no");
		assertThat(MessageService.normalize("iw")).isEqualTo("he_il");
		assertThat(MessageService.normalize("he_il#hebrew")).isEqualTo("he_il");
		assertThat(MessageService.normalize("xx_yy")).isEqualTo("en_us");
	}

	@Test
	void everyAliasPointsAtABundledLocale() {
		for (String language : List.of("en", "tr", "es", "de", "pt", "ru", "fr", "pl", "zh", "it", "nl", "uk", "ko",
				"ja", "id", "vi", "cs", "hu", "sv", "da", "no", "fi", "ro", "el", "ar", "fa", "th", "hi", "bg", "hr",
				"he")) {
			assertThat(MessageService.SUPPORTED).contains(MessageService.normalize(language));
		}
	}

	@Test
	void bundledLocalesShareTheSameKeysAndTags() {
		Map<String, String> english = load("en_us");
		assertThat(english).isNotEmpty();

		for (String locale : MessageService.SUPPORTED) {
			Map<String, String> translated = load(locale);
			assertThat(translated).as("%s keys", locale).containsOnlyKeys(english.keySet());

			for (Map.Entry<String, String> entry : english.entrySet()) {
				String key = entry.getKey();
				if (key.equals("prefix")) {
					continue;
				}
				assertThat(tags(translated.get(key))).as("%s tag parity in %s", locale, key)
						.containsExactlyInAnyOrderElementsOf(tags(entry.getValue()));
			}
		}
	}

	private static List<String> tags(String value) {
		List<String> tags = new ArrayList<>();
		Matcher matcher = TAG.matcher(value);
		while (matcher.find()) {
			tags.add(matcher.group());
		}
		return tags;
	}

	private static Map<String, String> load(String locale) {
		String path = "/messages/" + locale + ".yml";
		try (InputStream stream = MessageServiceTest.class.getResourceAsStream(path)) {
			assertThat(stream).as("resource %s", path).isNotNull();
			YamlConfiguration configuration = YamlConfiguration
					.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
			Map<String, String> messages = new LinkedHashMap<>();
			for (String key : new TreeSet<>(configuration.getKeys(true))) {
				if (configuration.isConfigurationSection(key)) {
					continue;
				}
				messages.put(key, configuration.getString(key));
			}
			return messages;
		} catch (Exception exception) {
			throw new AssertionError("Could not read " + path, exception);
		}
	}
}
