package dev.maliks.backpack.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.backpack.config.BackpackSettings.Backpack;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BackpackSettingsTest {

	@Test
	void emptyConfigStillYieldsUsableDefault() {
		BackpackSettings settings = BackpackSettings.load(new YamlConfiguration());

		Backpack backpack = settings.find("DEFAULT").orElseThrow();
		assertThat(backpack.id()).isEqualTo("default");
		assertThat(backpack.rows()).isEqualTo(6);
		assertThat(backpack.slots()).isEqualTo(54);
		assertThat(backpack.locked()).isFalse();
	}

	@Test
	void rowsAreClampedAndPermissionsTrimmed() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("backpacks.tiny.rows", 0);
		config.set("backpacks.huge.rows", 99);
		config.set("backpacks.gold.rows", 4);
		config.set("backpacks.gold.permission", "  maliks.backpack.gold  ");
		config.set("backpacks.open.permission", "   ");

		BackpackSettings settings = BackpackSettings.load(config);

		assertThat(settings.find("tiny").orElseThrow().rows()).isEqualTo(1);
		assertThat(settings.find("huge").orElseThrow().rows()).isEqualTo(6);
		Backpack gold = settings.find("Gold").orElseThrow();
		assertThat(gold.locked()).isTrue();
		assertThat(gold.permission()).isEqualTo("maliks.backpack.gold");
		assertThat(settings.find("open").orElseThrow().locked()).isFalse();
	}

	@Test
	void unknownIdIsAbsent() {
		BackpackSettings settings = BackpackSettings.load(new YamlConfiguration());

		assertThat(settings.find("nope")).isEmpty();
		assertThat(settings.find(null)).isEmpty();
		assertThat(settings.all()).hasSize(1);
	}
}
