package dev.maliks.audit.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.api.audit.AuditType;
import java.util.EnumSet;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class AuditSettingsTest {

	@Test
	void appliesDefaultsWhenConfigIsEmpty() {
		AuditSettings settings = AuditSettings.load(new YamlConfiguration());

		assertThat(settings.logged()).doesNotContain(AuditType.CONTAINER).doesNotContain(AuditType.GAME_MODE)
				.doesNotContain(AuditType.ECONOMY).contains(AuditType.CHAT, AuditType.SESSION, AuditType.BLOCK_BREAK);
		assertThat(settings.queueCapacity()).isEqualTo(20000);
		assertThat(settings.flushIntervalSeconds()).isEqualTo(5);
		assertThat(settings.batchSize()).isEqualTo(250);
		assertThat(settings.retentionDays()).isEqualTo(30);
		assertThat(settings.purgeIntervalMinutes()).isEqualTo(60);
		assertThat(settings.defaultLimit()).isEqualTo(15);
		assertThat(settings.maxLimit()).isEqualTo(100);
		assertThat(settings.blockHistoryLimit()).isEqualTo(15);
	}

	@Test
	void honoursTogglesAndClampsLimits() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("log.chat", false);
		config.set("log.container", true);
		config.set("queue-capacity", 10);
		config.set("flush-interval-seconds", 999);
		config.set("batch-size", 5000);
		config.set("retention-days", -3);
		config.set("query.max-limit", 50);
		config.set("query.default-limit", 500);

		AuditSettings settings = AuditSettings.load(config);

		assertThat(settings.logged()).doesNotContain(AuditType.CHAT).contains(AuditType.CONTAINER);
		assertThat(settings.queueCapacity()).isEqualTo(100);
		assertThat(settings.flushIntervalSeconds()).isEqualTo(300);
		assertThat(settings.batchSize()).isEqualTo(1000);
		assertThat(settings.retentionDays()).isZero();
		// default-limit is clamped down to max-limit.
		assertThat(settings.maxLimit()).isEqualTo(50);
		assertThat(settings.defaultLimit()).isEqualTo(50);
	}

	@Test
	void customIsAlwaysLoggedAndEmptySelectionIsSafe() {
		AuditSettings disabled = new AuditSettings(EnumSet.noneOf(AuditType.class), 100, 5, 10, 0, 60, 10, 50, 10);

		assertThat(disabled.logged()).isEmpty();
		assertThat(disabled.logs(AuditType.CUSTOM)).isTrue();
		assertThat(disabled.logs(AuditType.CHAT)).isFalse();
	}

	@Test
	void mapsConfigKeysToTypes() {
		assertThat(AuditSettings.key(AuditType.BLOCK_BREAK)).isEqualTo("block-break");
		assertThat(AuditSettings.key(AuditType.GAME_MODE)).isEqualTo("game-mode");
		assertThat(AuditSettings.type("block-break")).isEqualTo(AuditType.BLOCK_BREAK);
		assertThat(AuditSettings.type("GAME_MODE")).isEqualTo(AuditType.GAME_MODE);
		assertThat(AuditSettings.type("nope")).isNull();
		assertThat(AuditSettings.keys()).contains("block-break", "block-place", "chat", "command", "container", "death",
				"session", "teleport", "game-mode", "punishment", "economy");
	}
}
