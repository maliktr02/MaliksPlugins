package dev.maliks.chat.format;

import static org.assertj.core.api.Assertions.assertThat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ChatFormatTest {

	private static String plain(Component component) {
		return PlainTextComponentSerializer.plainText().serialize(component);
	}

	@Test
	void rendersPlaceholdersInOrder() {
		Component line = ChatFormat.render("<white><player></white>: <message>", Component.empty(), Component.empty(),
				"Notch", Component.text("global"), "hello world");

		assertThat(plain(line)).isEqualTo("Notch: hello world");
	}

	@Test
	void prefixAndSuffixKeepTheirMiniMessageTags() {
		Component prefix = MiniMessage.miniMessage().deserialize("<red>[Admin] </red>");
		Component line = ChatFormat.render("<prefix><white><player></white>: <message>", prefix, Component.empty(),
				"Notch", Component.text("global"), "hi");

		assertThat(plain(line)).isEqualTo("[Admin] Notch: hi");
		assertThat(LegacyComponentSerializer.legacySection().serialize(line)).contains("§c[Admin] ");
	}

	@Test
	void playerInputIsNeverInterpretedAsTags() {
		Component line = ChatFormat.render("<player>: <message>", Component.empty(), Component.empty(), "Notch",
				Component.text("global"), "<red>look <gradient>colors</gradient></red>");

		assertThat(plain(line)).isEqualTo("Notch: <red>look <gradient>colors</gradient></red>");
		// Nothing the player typed produced a color.
		assertThat(LegacyComponentSerializer.legacySection().serialize(line)).doesNotContain("§");
	}

	@Test
	void channelTagRendersTheDisplayedChannel() {
		Component line = ChatFormat.render("(<channel>) <player>: <message>", Component.empty(), Component.empty(),
				"Notch", MiniMessage.miniMessage().deserialize("<aqua>Global</aqua>"), "hi");

		assertThat(plain(line)).isEqualTo("(Global) Notch: hi");
	}
}
