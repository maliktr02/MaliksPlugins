package dev.maliks.perms.vault;

import dev.maliks.api.perms.PermissionCheck;
import dev.maliks.api.perms.PermissionContext;
import dev.maliks.perms.MaliksPermsPlugin;
import dev.maliks.perms.engine.PermsEngine;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Vault permission provider backed by {@link PermsEngine}.
 *
 * <p>
 * Vault is synchronous, so write operations wait briefly for the database. A
 * timeout or storage failure returns {@code false} instead of throwing into the
 * calling plugin.
 */
public final class VaultPermissionBridge extends Permission {

	private static final long TIMEOUT_SECONDS = 5L;

	private final MaliksPermsPlugin plugin;

	public VaultPermissionBridge(MaliksPermsPlugin plugin) {
		this.plugin = plugin;
		super.plugin = plugin;
	}

	@Override
	public String getName() {
		return "MaliksPerms";
	}

	@Override
	public boolean isEnabled() {
		return plugin.isEnabled();
	}

	@Override
	public boolean hasSuperPermsCompat() {
		return true;
	}

	@Override
	public boolean hasGroupSupport() {
		return true;
	}

	@Override
	public boolean playerHas(String world, String player, String permission) {
		UUID uuid = resolveUuid(player);
		if (uuid == null) {
			return false;
		}
		PermissionContext context = context(world);
		if (engine().settings().opBypass()) {
			Player online = Bukkit.getPlayer(uuid);
			if (online != null && online.isOp()) {
				return true;
			}
		}
		PermissionCheck check = engine().check(uuid, permission, context);
		if (check == PermissionCheck.TRUE) {
			return true;
		}
		if (check == PermissionCheck.FALSE) {
			return false;
		}
		return "true".equals(engine().settings().unmappedPermissions());
	}

	@Override
	public boolean playerAdd(String world, String player, String permission) {
		UUID uuid = resolveOrCreateUuid(player);
		if (uuid == null) {
			return false;
		}
		engine().ensureUser(uuid, player).join();
		return await(engine().setUserNode(uuid, permission, true, contextMap(world), 0L), false);
	}

	@Override
	public boolean playerRemove(String world, String player, String permission) {
		UUID uuid = resolveUuid(player);
		if (uuid == null) {
			return false;
		}
		return await(engine().removeUserNode(uuid, permission, contextMap(world)), false);
	}

	@Override
	public boolean groupHas(String world, String group, String permission) {
		return engine().groupHas(group, permission, context(world)) == PermissionCheck.TRUE;
	}

	@Override
	public boolean groupAdd(String world, String group, String permission) {
		return await(engine().setGroupNode(group, permission, true, contextMap(world), 0L), false);
	}

	@Override
	public boolean groupRemove(String world, String group, String permission) {
		return await(engine().removeGroupNode(group, permission, contextMap(world)), false);
	}

	@Override
	public boolean playerInGroup(String world, String player, String group) {
		UUID uuid = resolveUuid(player);
		return uuid != null && engine().groups(uuid).contains(group.toLowerCase(java.util.Locale.ROOT));
	}

	@Override
	public boolean playerAddGroup(String world, String player, String group) {
		UUID uuid = resolveOrCreateUuid(player);
		if (uuid == null) {
			return false;
		}
		engine().ensureUser(uuid, player).join();
		return await(engine().addUserGroup(uuid, group), false);
	}

	@Override
	public boolean playerRemoveGroup(String world, String player, String group) {
		UUID uuid = resolveUuid(player);
		if (uuid == null) {
			return false;
		}
		return await(engine().removeUserGroup(uuid, group), false);
	}

	@Override
	public String[] getPlayerGroups(String world, String player) {
		UUID uuid = resolveUuid(player);
		if (uuid == null) {
			return new String[0];
		}
		return engine().groups(uuid).toArray(String[]::new);
	}

	@Override
	public String getPrimaryGroup(String world, String player) {
		UUID uuid = resolveUuid(player);
		return uuid == null ? engine().settings().defaultGroup() : engine().primaryGroup(uuid);
	}

	@Override
	public String[] getGroups() {
		return engine().groupNames().toArray(String[]::new);
	}

	private PermsEngine engine() {
		return plugin.engine();
	}

	private PermissionContext context(String world) {
		return PermissionContext.ofWorld(world, plugin.context());
	}

	private static Map<String, String> contextMap(String world) {
		if (world == null || world.isBlank()) {
			return Map.of();
		}
		return Map.of("world", world.trim());
	}

	private UUID resolveUuid(String name) {
		if (name == null || name.isBlank()) {
			return null;
		}
		Player online = Bukkit.getPlayerExact(name);
		if (online != null) {
			return online.getUniqueId();
		}
		Optional<UUID> known = engine().findUserId(name);
		if (known.isPresent()) {
			return known.get();
		}
		org.bukkit.OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
		return cached == null ? null : cached.getUniqueId();
	}

	private UUID resolveOrCreateUuid(String name) {
		UUID uuid = resolveUuid(name);
		if (uuid != null) {
			return uuid;
		}
		org.bukkit.OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
		return cached == null ? null : cached.getUniqueId();
	}

	private static <T> T await(CompletableFuture<T> future, T fallback) {
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			return fallback;
		} catch (Exception exception) {
			Bukkit.getLogger().log(Level.WARNING, "MaliksPerms: Vault call did not complete", exception);
			return fallback;
		}
	}
}
