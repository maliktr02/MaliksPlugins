package dev.maliks.tab.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TabPlaceholdersTest {

	@Test
	void replacesEveryKnownPlaceholder() {
		String rendered = TabPlaceholders.apply("<white>%players%</white>/<white>%max_players%</white>",
				Map.of("players", "17", "max_players", "50"));

		assertThat(rendered).isEqualTo("<white>17</white>/<white>50</white>");
	}

	@Test
	void leavesUnknownPlaceholdersAlone() {
		assertThat(TabPlaceholders.apply("ping %ping% ms", Map.of("players", "1"))).isEqualTo("ping %ping% ms");
	}

	@Test
	void textWithoutPercentSignsIsUntouched() {
		assertThat(TabPlaceholders.apply("<bold>Hello</bold>", Map.of("players", "1"))).isEqualTo("<bold>Hello</bold>");
		assertThat(TabPlaceholders.apply(null, Map.of())).isNull();
	}
}
