package dev.maliks.perms.bukkit;

import dev.maliks.api.perms.PermissionContext;
import dev.maliks.perms.engine.PermsEngine;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;

/**
 * Replaces each player's {@link Permissible} with {@link PermsPermissible}.
 *
 * <p>
 * CraftBukkit stores the permissible in a {@code perm} field on the player
 * class hierarchy. The original instance is kept so it can be restored when the
 * plugin disables.
 */
public final class BukkitPermsInjector {

	private final Logger logger;
	private final Map<UUID, Permissible> originals = new ConcurrentHashMap<>();
	private final Map<UUID, PermsPermissible> injected = new ConcurrentHashMap<>();
	private boolean warned;

	public BukkitPermsInjector(Logger logger) {
		this.logger = logger;
	}

	/** Injects the custom permissible into an online player. */
	public void inject(Player player, PermsEngine engine, Supplier<PermissionContext> context) {
		UUID uuid = player.getUniqueId();
		PermsPermissible existing = injected.get(uuid);
		if (existing != null && existing == readField(player)) {
			return;
		}
		try {
			Field field = findPermField(player.getClass());
			if (field == null) {
				warnOnce("Could not find the player 'perm' field; MaliksPerms checks fall back to Bukkit.");
				return;
			}
			field.setAccessible(true);
			Object current = field.get(player);
			if (current instanceof PermsPermissible) {
				injected.put(uuid, (PermsPermissible) current);
				return;
			}
			PermsPermissible replacement = new PermsPermissible(player, engine, context);
			field.set(player, replacement);
			injected.put(uuid, replacement);
			if (current instanceof Permissible permissible) {
				originals.put(uuid, permissible);
			}
		} catch (ReflectiveOperationException | RuntimeException exception) {
			warnOnce("Could not replace the permissible for " + player.getName() + ": " + exception.getMessage());
		}
	}

	/** Restores the original permissible of a player. */
	public void restore(Player player) {
		UUID uuid = player.getUniqueId();
		Permissible original = originals.remove(uuid);
		injected.remove(uuid);
		if (original == null) {
			return;
		}
		try {
			Field field = findPermField(player.getClass());
			if (field != null) {
				field.setAccessible(true);
				field.set(player, original);
			}
		} catch (ReflectiveOperationException | RuntimeException exception) {
			warnOnce("Could not restore the permissible for " + player.getName() + ": " + exception.getMessage());
		}
	}

	/** Restores every online player. */
	public void restoreAll() {
		for (Player player : Bukkit.getOnlinePlayers()) {
			restore(player);
		}
		originals.clear();
		injected.clear();
	}

	private static Object readField(Player player) {
		try {
			Field field = findPermField(player.getClass());
			if (field == null) {
				return null;
			}
			field.setAccessible(true);
			return field.get(player);
		} catch (ReflectiveOperationException | RuntimeException exception) {
			return null;
		}
	}

	private static Field findPermField(Class<?> type) {
		for (Class<?> current = type; current != null; current = current.getSuperclass()) {
			try {
				Field field = current.getDeclaredField("perm");
				if (Permissible.class.isAssignableFrom(field.getType())) {
					return field;
				}
			} catch (NoSuchFieldException ignored) {
				// Keep walking up the hierarchy.
			}
		}
		return null;
	}

	private void warnOnce(String message) {
		if (!warned) {
			warned = true;
			logger.warning(message);
		}
	}
}
