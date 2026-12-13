package dev.maliks.opt.limit;

import dev.maliks.api.MaliksScheduler;
import dev.maliks.opt.config.OptSettings.EntityLimitsSettings;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.ItemSpawnEvent;

/**
 * Per-chunk entity caps.
 *
 * <p>
 * Caps are enforced when an entity spawns: the chunk already owns the entity at
 * that point, so counting its current contents is enough to decide without a
 * separate bookkeeping structure. Oversized chunks left behind by an earlier
 * configuration can be trimmed by the optional culling task, which never
 * removes players, villagers, tamed animals, named entities, armour stands or
 * entities riding something.
 */
public final class EntityLimiter implements Listener {

	private static final List<EntityGroup> CULL_ORDER = List.of(EntityGroup.ITEM, EntityGroup.MONSTER,
			EntityGroup.WATER, EntityGroup.AMBIENT, EntityGroup.ANIMAL);

	private volatile EntityLimitsSettings settings;
	private final LongAdder blockedSpawns = new LongAdder();
	private MaliksScheduler.MaliksTask cullTask;

	public EntityLimiter(EntityLimitsSettings settings) {
		this.settings = settings;
	}

	/** Replaces the settings after {@code /opt reload}. */
	public void reload(EntityLimitsSettings settings) {
		this.settings = settings;
	}

	/** Starts or restarts the optional culling task. */
	public void restartCulling(MaliksScheduler scheduler) {
		if (cullTask != null) {
			cullTask.cancel();
			cullTask = null;
		}
		EntityLimitsSettings current = settings;
		if (!current.enabled() || !current.cullEnabled()) {
			return;
		}
		long period = current.cullIntervalSeconds() * 20L;
		cullTask = scheduler.runSyncTimer(this::cullOnce, period, period);
	}

	/** Stops the culling task. */
	public void stop() {
		if (cullTask != null) {
			cullTask.cancel();
			cullTask = null;
		}
	}

	/** Number of spawns rejected since startup. */
	public long blockedSpawns() {
		return blockedSpawns.sum();
	}

	@EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
	public void onCreatureSpawn(CreatureSpawnEvent event) {
		EntityLimitsSettings current = settings;
		if (!current.enabled()) {
			return;
		}
		if (current.ignoreCustomSpawns() && event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) {
			return;
		}
		EntityGroup group = EntityGroup.of(event.getEntityType());
		if (group == EntityGroup.OTHER) {
			return;
		}
		if (overLimit(current, group, event.getLocation(), event.getEntity())) {
			event.setCancelled(true);
			blockedSpawns.increment();
		}
	}

	@EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
	public void onItemSpawn(ItemSpawnEvent event) {
		EntityLimitsSettings current = settings;
		if (!current.enabled()) {
			return;
		}
		if (overLimit(current, EntityGroup.ITEM, event.getLocation(), event.getEntity())) {
			event.setCancelled(true);
			blockedSpawns.increment();
		}
	}

	private boolean overLimit(EntityLimitsSettings current, EntityGroup group, Location location, Entity self) {
		if (isDisabledWorld(current, location.getWorld())) {
			return false;
		}
		int cap = capOf(current, group);
		int totalCap = current.total();
		if (cap < 0 && totalCap < 0) {
			return false;
		}
		int groupCount = 0;
		int totalCount = 0;
		for (Entity entity : location.getChunk().getEntities()) {
			if (entity == self) {
				continue;
			}
			EntityGroup existing = EntityGroup.of(entity.getType());
			if (existing == EntityGroup.OTHER) {
				continue;
			}
			totalCount++;
			if (existing == group) {
				groupCount++;
			}
		}
		return (cap >= 0 && groupCount + 1 > cap) || (totalCap >= 0 && totalCount + 1 > totalCap);
	}

	private void cullOnce() {
		EntityLimitsSettings current = settings;
		if (!current.enabled() || !current.cullEnabled()) {
			return;
		}
		int budget = current.cullMaxRemovalsPerCycle();
		if (budget <= 0) {
			return;
		}
		for (World world : Bukkit.getWorlds()) {
			if (budget <= 0) {
				return;
			}
			if (isDisabledWorld(current, world)) {
				continue;
			}
			for (Chunk chunk : world.getLoadedChunks()) {
				if (budget <= 0) {
					return;
				}
				budget -= cullChunk(current, chunk, budget);
			}
		}
	}

	private int cullChunk(EntityLimitsSettings current, Chunk chunk, int budget) {
		Entity[] entities = chunk.getEntities();
		Map<EntityGroup, Integer> counts = new EnumMap<>(EntityGroup.class);
		for (Entity entity : entities) {
			counts.merge(EntityGroup.of(entity.getType()), 1, Integer::sum);
		}
		int removed = 0;
		for (EntityGroup group : CULL_ORDER) {
			int cap = capOf(current, group);
			int excess = counts.getOrDefault(group, 0) - cap;
			if (cap < 0 || excess <= 0) {
				continue;
			}
			for (Entity entity : entities) {
				if (removed >= budget || excess <= 0) {
					break;
				}
				if (EntityGroup.of(entity.getType()) != group || isProtected(entity)) {
					continue;
				}
				entity.remove();
				removed++;
				excess--;
			}
		}
		return removed;
	}

	private static boolean isProtected(Entity entity) {
		if (entity instanceof Player || entity instanceof ArmorStand || entity instanceof Villager) {
			return true;
		}
		if (entity instanceof Tameable tameable && tameable.isTamed()) {
			return true;
		}
		return entity.customName() != null || entity.getVehicle() != null;
	}

	private static boolean isDisabledWorld(EntityLimitsSettings current, World world) {
		return world != null && current.disabledWorlds().contains(world.getName().toLowerCase(Locale.ROOT));
	}

	private static int capOf(EntityLimitsSettings current, EntityGroup group) {
		return switch (group) {
			case MONSTER -> current.monsters();
			case ANIMAL -> current.animals();
			case WATER -> current.water();
			case AMBIENT -> current.ambient();
			case ITEM -> current.items();
			case OTHER -> -1;
		};
	}
}
