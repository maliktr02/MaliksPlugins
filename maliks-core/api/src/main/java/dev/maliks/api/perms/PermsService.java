package dev.maliks.api.perms;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Read-only permissions API shared through {@code MaliksServices}.
 *
 * <p>
 * Resolve it with:
 *
 * <pre>{@code
 * PermsService perms = api.services().find(PermsService.class).orElse(null);
 * boolean canFly = perms != null && perms.has(playerId, "essentials.fly");
 * }</pre>
 *
 * <p>
 * Lookups are served from an in-memory snapshot and never block on the
 * database. Mutations happen through the {@code /perms} command or the
 * {@code PermsService} implementation owned by MaliksPerms.
 */
public interface PermsService {

	/** Evaluates a permission in the given context. */
	PermissionCheck check(UUID player, String permission, PermissionContext context);

	/** Evaluates a permission without a world or server restriction. */
	default PermissionCheck check(UUID player, String permission) {
		return check(player, permission, PermissionContext.EMPTY);
	}

	/** True only when a node explicitly grants the permission. */
	default boolean has(UUID player, String permission, PermissionContext context) {
		return check(player, permission, context) == PermissionCheck.TRUE;
	}

	/** True only when a node explicitly grants the permission. */
	default boolean has(UUID player, String permission) {
		return check(player, permission, PermissionContext.EMPTY) == PermissionCheck.TRUE;
	}

	/** Effective prefix for chat rendering. */
	Optional<String> prefix(UUID player, PermissionContext context);

	/** Effective suffix for chat rendering. */
	Optional<String> suffix(UUID player, PermissionContext context);

	/** Primary group name, falling back to the configured default group. */
	String primaryGroup(UUID player);

	/** Effective groups including the primary group and inherited parents. */
	Set<String> groups(UUID player);

	/** Snapshot of a group by name (case-insensitive). */
	Optional<GroupData> group(String name);

	/** All known group names. */
	Set<String> groupNames();

	/** Reloads the in-memory snapshot from storage. */
	CompletableFuture<Void> reload();
}
