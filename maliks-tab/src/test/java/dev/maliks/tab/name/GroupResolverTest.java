package dev.maliks.tab.name;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.tab.config.TabSettings.NameGroup;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GroupResolverTest {

	private static final UUID PLAYER = UUID.randomUUID();

	private final GroupResolver resolver = new GroupResolver(List.of(new NameGroup("admin", "<red>", ""),
			new NameGroup("vip", "<gold>", ""), new NameGroup("default", "<gray>", "")));

	@Test
	void primaryGroupWinsCaseInsensitively() {
		assertThat(resolver.resolve(PLAYER, node -> false, "Admin")).contains("admin");
	}

	@Test
	void unknownPrimaryGroupFallsBackToPermissions() {
		assertThat(resolver.resolve(PLAYER, node -> node.equals("maliks.tab.group.vip"), "ghost")).contains("vip");
	}

	@Test
	void permissionMatchUsesConfigurationOrder() {
		Set<String> granted = Set.of("maliks.tab.group.vip", "maliks.tab.group.admin");

		assertThat(resolver.resolve(PLAYER, granted::contains, null)).contains("admin");
	}

	@Test
	void defaultGroupAppliesWhenNothingMatches() {
		assertThat(resolver.resolve(PLAYER, node -> false, null)).contains("default");
	}

	@Test
	void noMatchWithoutDefaultGroupIsEmpty() {
		GroupResolver noDefault = new GroupResolver(List.of(new NameGroup("admin", "<red>", "")));

		assertThat(noDefault.resolve(PLAYER, node -> false, null)).isEmpty();
	}

	@Test
	void teamNamesAreShortAndStable() {
		assertThat(GroupResolver.teamName(0)).isEqualTo("mt0");
		assertThat(GroupResolver.teamName(42)).isEqualTo("mt42");
	}
}
