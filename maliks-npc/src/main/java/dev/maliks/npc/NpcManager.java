package dev.maliks.npc;

import dev.maliks.npc.config.NpcSettings;
import dev.maliks.npc.storage.NpcRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

/**
 * Owns the live NPC entities and the in-memory definition cache.
 *
 * <p>
 * NPCs are armour stands with a player head, built only from public Bukkit and
 * Paper APIs: no fake players, no packets, no NMS. Entities are
 * {@code persistent(false)} so the world file never keeps a copy; the database
 * is the single source of truth and missing stands are re-summoned on a timer,
 * which also recovers from world reloads and over-eager cleanup plugins.
 */
public final class NpcManager {

	private final MaliksNpcPlugin plugin;
	private final NpcRepository repository;

	private final Map<String, NpcDefinition> definitions = new ConcurrentHashMap<>();
	private final Map<String, UUID> entityIds = new ConcurrentHashMap<>();
	private final Map<UUID, String> npcIds = new ConcurrentHashMap<>();
	private final Map<String, Map<UUID, Long>> cooldowns = new ConcurrentHashMap<>();

	private volatile boolean loaded;

	public NpcManager(MaliksNpcPlugin plugin, NpcRepository repository) {
		this.plugin = plugin;
		this.repository = repository;
	}

	/** True once the first storage load finished. */
	public boolean loaded() {
		return loaded;
	}

	/** Reads every NPC and summons the ones in loaded worlds. */
	public void load() {
		repository.loadAll().thenAccept(rows -> {
			plugin.api().scheduler().runSync(() -> {
				definitions.clear();
				for (NpcDefinition definition : rows) {
					definitions.put(definition.id(), definition);
					spawn(definition);
				}
				loaded = true;
				plugin.getLogger().info("Summoned " + entityIds.size() + " of " + rows.size() + " NPCs.");
			});
		}).exceptionally(error -> {
			plugin.getLogger().log(Level.SEVERE, "Could not load NPCs", error);
			return null;
		});
	}

	/** All definitions sorted by id. */
	public Collection<NpcDefinition> all() {
		List<NpcDefinition> sorted = new ArrayList<>(definitions.values());
		sorted.sort((left, right) -> left.id().compareTo(right.id()));
		return sorted;
	}

	/** Definition by id, or {@code null}. */
	public NpcDefinition definition(String id) {
		return definitions.get(id);
	}

	/** The NPC an entity belongs to, or {@code null} for foreign entities. */
	public NpcDefinition byEntity(UUID entityId) {
		String id = npcIds.get(entityId);
		return id == null ? null : definitions.get(id);
	}

	/** Creates, summons and stores an NPC; must run on the main thread. */
	public void create(NpcDefinition definition) {
		definitions.put(definition.id(), definition);
		spawn(definition);
		persist(definition);
	}

	/** Removes the entity and the row; must run on the main thread. */
	public void remove(String id) {
		definitions.remove(id);
		despawn(id);
		cooldowns.remove(id);
		repository.delete(id).exceptionally(error -> {
			plugin.getLogger().log(Level.WARNING, "Could not delete NPC " + id, error);
			return null;
		});
	}

	/** Replaces a definition, respawns its stand and persists it. */
	public void update(NpcDefinition definition) {
		definitions.put(definition.id(), definition);
		despawn(definition.id());
		spawn(definition);
		persist(definition);
	}

	/** Summons every missing stand in loaded worlds; main thread only. */
	public void respawnMissing() {
		if (!loaded) {
			return;
		}
		for (NpcDefinition definition : definitions.values()) {
			if (!alive(definition.id())) {
				spawn(definition);
			}
		}
	}

	/** Kills every tracked stand (disable and reload). */
	public void despawnAll() {
		for (String id : new ArrayList<>(entityIds.keySet())) {
			despawn(id);
		}
		definitions.clear();
		cooldowns.clear();
	}

	/**
	 * Applies the cooldown bookkeeping and the trigger side check.
	 *
	 * @param leftClick
	 *            true for a left click, false for a right click
	 * @return false when the click is ignored
	 */
	public boolean trigger(Player player, NpcDefinition definition, boolean leftClick) {
		NpcSettings settings = plugin.settings();
		switch (settings.trigger()) {
			case LEFT : {
				if (!leftClick) {
					return false;
				}
				break;
			}
			case RIGHT : {
				if (leftClick) {
					return false;
				}
				break;
			}
			default :
				break;
		}
		if (settings.cooldownMillis() <= 0) {
			return true;
		}
		long now = System.currentTimeMillis();
		Map<UUID, Long> perPlayer = cooldowns.computeIfAbsent(definition.id(), id -> new ConcurrentHashMap<>());
		Long last = perPlayer.get(player.getUniqueId());
		if (last != null && now - last < settings.cooldownMillis()) {
			return false;
		}
		perPlayer.put(player.getUniqueId(), now);
		return true;
	}

	// ------------------------------------------------------------------ entity

	private boolean alive(String id) {
		UUID entityId = entityIds.get(id);
		if (entityId == null) {
			return false;
		}
		NpcDefinition definition = definitions.get(id);
		World world = definition == null ? null : Bukkit.getWorld(definition.world());
		return world != null && world.getEntity(entityId) != null;
	}

	private void spawn(NpcDefinition definition) {
		if (alive(definition.id())) {
			return;
		}
		World world = Bukkit.getWorld(definition.world());
		if (world == null) {
			plugin.messages().send(Bukkit.getConsoleSender(), "npc.world-missing",
					dev.maliks.api.Placeholder.of("id", definition.id()));
			return;
		}
		Location location = new Location(world, definition.x(), definition.y(), definition.z(),
				(float) definition.yaw(), 0F);
		ItemStack head = head(definition);
		NpcSettings settings = plugin.settings();
		ArmorStand stand = world.spawn(location, ArmorStand.class, entity -> {
			entity.setGravity(false);
			entity.setBasePlate(false);
			entity.setArms(settings.arms());
			entity.setInvulnerable(true);
			entity.setPersistent(false);
			entity.setRemoveWhenFarAway(false);
			entity.setCollidable(false);
			entity.customName(plugin.messages().parse(definition.name()));
			entity.setCustomNameVisible(settings.hologram());
			if (entity.getEquipment() != null) {
				entity.getEquipment().setHelmet(head);
			}
		});
		entityIds.put(definition.id(), stand.getUniqueId());
		npcIds.put(stand.getUniqueId(), definition.id());
	}

	private void despawn(String id) {
		UUID entityId = entityIds.remove(id);
		if (entityId == null) {
			return;
		}
		npcIds.remove(entityId);
		if (Bukkit.isPrimaryThread()) {
			org.bukkit.entity.Entity entity = Bukkit.getEntity(entityId);
			if (entity != null) {
				entity.remove();
			}
		} else {
			plugin.api().scheduler().runSync(() -> {
				org.bukkit.entity.Entity entity = Bukkit.getEntity(entityId);
				if (entity != null) {
					entity.remove();
				}
			});
		}
	}

	@SuppressWarnings("deprecation")
	private ItemStack head(NpcDefinition definition) {
		ItemStack head = new ItemStack(Material.PLAYER_HEAD);
		String skin = definition.skin();
		if (skin == null || skin.isBlank()) {
			return head;
		}
		ItemMeta meta = head.getItemMeta();
		if (meta instanceof SkullMeta skullMeta) {
			PlayerProfile profile = Bukkit.getOfflinePlayer(skin).getPlayerProfile();
			if (profile != null) {
				skullMeta.setOwnerProfile(profile);
				head.setItemMeta(meta);
			}
		}
		return head;
	}

	private void persist(NpcDefinition definition) {
		repository.upsert(definition).exceptionally(error -> {
			plugin.getLogger().log(Level.WARNING, "Could not store NPC " + definition.id(), error);
			return null;
		});
	}
}
