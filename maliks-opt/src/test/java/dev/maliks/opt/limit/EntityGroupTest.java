package dev.maliks.opt.limit;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

class EntityGroupTest {

	@Test
	void classifiesHostileMobs() {
		assertThat(EntityGroup.of(EntityType.ZOMBIE)).isEqualTo(EntityGroup.MONSTER);
		assertThat(EntityGroup.of(EntityType.SKELETON)).isEqualTo(EntityGroup.MONSTER);
		assertThat(EntityGroup.of(EntityType.SLIME)).isEqualTo(EntityGroup.MONSTER);
		assertThat(EntityGroup.of(EntityType.ENDER_DRAGON)).isEqualTo(EntityGroup.MONSTER);
	}

	@Test
	void classifiesPassiveAnimals() {
		assertThat(EntityGroup.of(EntityType.COW)).isEqualTo(EntityGroup.ANIMAL);
		assertThat(EntityGroup.of(EntityType.PIG)).isEqualTo(EntityGroup.ANIMAL);
		assertThat(EntityGroup.of(EntityType.WOLF)).isEqualTo(EntityGroup.ANIMAL);
	}

	@Test
	void classifiesWaterAndAmbientCreatures() {
		assertThat(EntityGroup.of(EntityType.SQUID)).isEqualTo(EntityGroup.WATER);
		assertThat(EntityGroup.of(EntityType.DOLPHIN)).isEqualTo(EntityGroup.WATER);
		assertThat(EntityGroup.of(EntityType.BAT)).isEqualTo(EntityGroup.AMBIENT);
	}

	@Test
	void classifiesDroppedItems() {
		assertThat(EntityGroup.of(EntityType.ITEM)).isEqualTo(EntityGroup.ITEM);
	}

	@Test
	void leavesEverythingElseAlone() {
		assertThat(EntityGroup.of(EntityType.PLAYER)).isEqualTo(EntityGroup.OTHER);
		assertThat(EntityGroup.of(EntityType.VILLAGER)).isEqualTo(EntityGroup.OTHER);
		assertThat(EntityGroup.of(EntityType.ARMOR_STAND)).isEqualTo(EntityGroup.OTHER);
		assertThat(EntityGroup.of(EntityType.UNKNOWN)).isEqualTo(EntityGroup.OTHER);
		assertThat(EntityGroup.of(null)).isEqualTo(EntityGroup.OTHER);
	}
}
