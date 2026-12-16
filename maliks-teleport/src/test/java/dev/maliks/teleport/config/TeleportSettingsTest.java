package dev.maliks.teleport.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class TeleportSettingsTest {

	@Test
	void appliesSensibleDefaults() {
		TeleportSettings settings = TeleportSettings.load(new YamlConfiguration());

		assertThat(settings.homes().defaultLimit()).isEqualTo(3);
		assertThat(settings.homes().permissionCeiling()).isEqualTo(100);
		assertThat(settings.homes().defaultName()).isEqualTo("home");
		assertThat(settings.homes().maxNameLength()).isEqualTo(16);
		assertThat(settings.warps().maxNameLength()).isEqualTo(32);
		assertThat(settings.warps().filterByPermission()).isTrue();
		assertThat(settings.teleport().warmupSeconds()).isEqualTo(3);
		assertThat(settings.teleport().cooldownSeconds()).isEqualTo(5);
		assertThat(settings.teleport().cancelOnMove()).isTrue();
		assertThat(settings.teleport().moveTolerance()).isEqualTo(0.5);
		assertThat(settings.tpa().enabled()).isTrue();
		assertThat(settings.tpa().requestTimeoutSeconds()).isEqualTo(60);
		assertThat(settings.tpa().maxOutgoing()).isEqualTo(3);
		assertThat(settings.spawn().enabled()).isTrue();
		assertThat(settings.rtp().enabled()).isTrue();
		assertThat(settings.rtp().minRadius()).isEqualTo(100.0);
		assertThat(settings.rtp().maxRadius()).isEqualTo(5000.0);
		assertThat(settings.rtp().attempts()).isEqualTo(32);
		assertThat(settings.rtp().unsafeBlocks()).contains(Material.LAVA, Material.WATER, Material.CACTUS);
	}

	@Test
	void readsConfiguredValues() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("homes.default-limit", 5);
		config.set("homes.default-name", " Base ");
		config.set("warps.filter-by-permission", false);
		config.set("teleport.warmup-seconds", 0);
		config.set("teleport.move-tolerance", 2.0);
		config.set("tpa.enabled", false);
		config.set("spawn.enabled", false);
		config.set("rtp.enabled", false);
		config.set("rtp.min-radius", 50);
		config.set("rtp.max-radius", 10);
		config.set("rtp.disabled-worlds", java.util.List.of("World_Nether"));
		config.set("rtp.unsafe-blocks", java.util.List.of("lava", "not_a_block"));

		TeleportSettings settings = TeleportSettings.load(config);

		assertThat(settings.homes().defaultLimit()).isEqualTo(5);
		assertThat(settings.homes().defaultName()).isEqualTo("base");
		assertThat(settings.warps().filterByPermission()).isFalse();
		assertThat(settings.teleport().warmupSeconds()).isZero();
		assertThat(settings.teleport().moveTolerance()).isEqualTo(2.0);
		assertThat(settings.tpa().enabled()).isFalse();
		assertThat(settings.spawn().enabled()).isFalse();
		assertThat(settings.rtp().enabled()).isFalse();
		assertThat(settings.rtp().minRadius()).isEqualTo(50.0);
		assertThat(settings.rtp().maxRadius()).isEqualTo(51.0);
		assertThat(settings.rtp().isWorldDisabled("world_nether")).isTrue();
		assertThat(settings.rtp().isWorldDisabled("world")).isFalse();
		assertThat(settings.rtp().unsafeBlocks()).containsExactly(Material.LAVA);
	}

	@Test
	void validatesNames() {
		assertThat(TeleportSettings.isValidName("home", 16)).isTrue();
		assertThat(TeleportSettings.isValidName("base_1-a", 16)).isTrue();
		assertThat(TeleportSettings.isValidName("", 16)).isFalse();
		assertThat(TeleportSettings.isValidName("Home", 16)).isFalse();
		assertThat(TeleportSettings.isValidName("has space", 16)).isFalse();
		assertThat(TeleportSettings.isValidName("toolongname", 5)).isFalse();
	}
}
