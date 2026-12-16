package dev.maliks.kits.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class KitSettingsTest {

	@Test
	void appliesDefaultsWithoutKits() {
		KitSettings settings = KitSettings.load(new YamlConfiguration());

		assertThat(settings.defaultCooldownSeconds()).isEqualTo(3600L);
		assertThat(settings.cooldownTiers()).isEmpty();
		assertThat(settings.kits()).isEmpty();
		assertThat(settings.kit("starter")).isNull();
	}

	@Test
	void parsesKitsItemsEnchantmentsAndTiers() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("default-cooldown-seconds", 600);
		config.set("cooldowns.tiers.vip", 0.5);
		config.set("cooldowns.tiers.elite", 1.5);
		config.set("cooldowns.tiers.negative", -2.0);
		config.set("cooldowns.tiers.bad key!", 0.2);

		config.set("kits.starter.display-name", "<green>Starter</green>");
		config.set("kits.starter.icon", "CHEST");
		config.set("kits.starter.items",
				List.of(Map.of("material", "STONE_SWORD", "amount", 1, "name", "<aqua>Blade</aqua>", "enchantments",
						Map.of("sharpness", 2)), Map.of("material", "BREAD", "amount", 999),
						Map.of("material", "NOT_AN_ITEM", "amount", 1)));
		config.set("kits.starter.commands", List.of("say <player> opened <kit>"));
		config.set("kits.starter.messages", List.of("<green>Done</green>"));

		config.set("kits.VIP.icon", "NOT_AN_ICON");
		config.set("kits.VIP.cooldown-seconds", 0);
		config.set("kits.VIP.permission", " maliks.kits.vip ");
		config.set("kits.VIP.one-time", true);
		config.set("kits.Bad Name.display-name", "ignored");

		KitSettings settings = KitSettings.load(config);

		assertThat(settings.defaultCooldownSeconds()).isEqualTo(600L);
		assertThat(settings.cooldownTiers()).containsEntry("vip", 0.5).containsEntry("elite", 1.0)
				.containsEntry("negative", 0.0).doesNotContainKey("bad key!");
		assertThat(settings.kits()).containsOnlyKeys("starter", "vip");

		KitDefinition starter = settings.kit("starter");
		assertThat(starter.displayName()).isEqualTo("<green>Starter</green>");
		assertThat(starter.icon()).isEqualTo(Material.CHEST);
		assertThat(starter.cooldownSeconds()).isEqualTo(600L);
		assertThat(starter.permission()).isEmpty();
		assertThat(starter.oneTime()).isFalse();
		assertThat(starter.items()).hasSize(2);
		KitItem sword = starter.items().getFirst();
		assertThat(sword.material()).isEqualTo(Material.STONE_SWORD);
		assertThat(sword.amount()).isEqualTo(1);
		assertThat(sword.name()).isEqualTo("<aqua>Blade</aqua>");
		assertThat(sword.enchantments()).containsEntry("sharpness", 2);
		assertThat(starter.items().get(1).amount()).isEqualTo(64);
		assertThat(starter.commands()).containsExactly("say <player> opened <kit>");
		assertThat(starter.messages()).containsExactly("<green>Done</green>");

		KitDefinition vip = settings.kit("vip");
		assertThat(vip.displayName()).isEqualTo("vip");
		assertThat(vip.icon()).isEqualTo(Material.CHEST);
		assertThat(vip.cooldownSeconds()).isZero();
		assertThat(vip.permission()).isEqualTo("maliks.kits.vip");
		assertThat(vip.oneTime()).isTrue();
		assertThat(vip.items()).isEmpty();
	}

	@Test
	void validatesKitIdsAndFormatsNames() {
		assertThat(KitSettings.isValidKitId("starter")).isTrue();
		assertThat(KitSettings.isValidKitId("pvp_1-a")).isTrue();
		assertThat(KitSettings.isValidKitId("")).isFalse();
		assertThat(KitSettings.isValidKitId("Bad")).isFalse();
		assertThat(KitSettings.isValidKitId("has space")).isFalse();
		assertThat(KitSettings.isValidKitId("a".repeat(33))).isFalse();

		assertThat(KitDefinition.readableMaterial(Material.DIAMOND_SWORD)).isEqualTo("Diamond Sword");
		assertThat(KitDefinition.readableMaterial(Material.BREAD)).isEqualTo("Bread");
	}
}
