package dev.maliks.npc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NpcDefinitionTest {

	@Test
	void idsAreNormalisedAndValidated() {
		assertThat(NpcDefinition.normalizeId("Quest_Giver-1")).isEqualTo("quest_giver-1");
		assertThat(NpcDefinition.isValidId("quest_giver-1")).isTrue();
		assertThat(NpcDefinition.isValidId("with space")).isFalse();
		assertThat(NpcDefinition.isValidId("with.dots")).isFalse();
		assertThat(NpcDefinition.isValidId("ünïcödé")).isFalse();
		assertThat(NpcDefinition.isValidId("a".repeat(32))).isTrue();
		assertThat(NpcDefinition.isValidId("a".repeat(33))).isFalse();
		assertThat(NpcDefinition.isValidId(null)).isFalse();
	}

	@Test
	void actionsParseCaseInsensitively() {
		assertThat(NpcAction.parse("message")).isEqualTo(NpcAction.MESSAGE);
		assertThat(NpcAction.parse(" CONSOLE ")).isEqualTo(NpcAction.CONSOLE);
		assertThat(NpcAction.parse("nope")).isNull();
		assertThat(NpcAction.parse(null)).isNull();
		assertThat(NpcAction.PLAYER.key()).isEqualTo("player");
	}
}
