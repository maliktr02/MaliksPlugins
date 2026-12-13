package dev.maliks.opt.limit;

import java.util.EnumMap;
import java.util.Map;
import org.bukkit.entity.Ambient;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.WaterMob;

/**
 * Coarse entity groups used by the per-chunk limits.
 *
 * <p>
 * The groups are fixed on purpose: server owners configure caps per group, not
 * a list of hundreds of entity types. The classification is derived from the
 * Bukkit interfaces, so it stays correct when Minecraft adds new mobs.
 */
public enum EntityGroup {
	MONSTER, ANIMAL, WATER, AMBIENT, ITEM, OTHER;

	private static final Map<EntityType, EntityGroup> CACHE = new EnumMap<>(EntityType.class);

	static {
		for (EntityType type : EntityType.values()) {
			CACHE.put(type, classify(type));
		}
	}

	/** Returns the group of the given type. */
	public static EntityGroup of(EntityType type) {
		return type == null ? OTHER : CACHE.getOrDefault(type, OTHER);
	}

	private static EntityGroup classify(EntityType type) {
		if (type == EntityType.ITEM) {
			return ITEM;
		}
		Class<? extends Entity> entityClass = type.getEntityClass();
		if (entityClass == null) {
			return OTHER;
		}
		if (Enemy.class.isAssignableFrom(entityClass) || Boss.class.isAssignableFrom(entityClass)) {
			return MONSTER;
		}
		if (WaterMob.class.isAssignableFrom(entityClass)) {
			return WATER;
		}
		if (Ambient.class.isAssignableFrom(entityClass)) {
			return AMBIENT;
		}
		if (Animals.class.isAssignableFrom(entityClass)) {
			return ANIMAL;
		}
		return OTHER;
	}
}
