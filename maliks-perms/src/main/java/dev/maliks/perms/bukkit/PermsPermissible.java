package dev.maliks.perms.bukkit;

import dev.maliks.api.perms.PermissionCheck;
import dev.maliks.api.perms.PermissionContext;
import dev.maliks.perms.config.PermsSettings;
import dev.maliks.perms.engine.PermsEngine;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissibleBase;

/**
 * Custom {@link PermissibleBase} that answers permission checks from the
 * MaliksPerms snapshot.
 *
 * <p>
 * Explicit nodes always win: a grant returns {@code true}, a deny returns
 * {@code false}. When no node matches, {@code op-bypass} and
 * {@code unmapped-permissions} decide whether Bukkit's default logic runs.
 */
public final class PermsPermissible extends PermissibleBase {

	private final Player player;
	private final PermsEngine engine;
	private final Supplier<PermissionContext> context;

	public PermsPermissible(Player player, PermsEngine engine, Supplier<PermissionContext> context) {
		super(player);
		this.player = player;
		this.engine = engine;
		this.context = context;
	}

	@Override
	public boolean isPermissionSet(String name) {
		if (engine.check(player.getUniqueId(), name, currentContext()) != PermissionCheck.UNDEFINED) {
			return true;
		}
		return super.isPermissionSet(name);
	}

	@Override
	public boolean hasPermission(String name) {
		return resolve(name, currentContext(), () -> super.hasPermission(name));
	}

	private PermissionContext currentContext() {
		return PermissionContext.ofWorld(player.getWorld().getName(), context.get());
	}

	private boolean resolve(String permission, PermissionContext resolved,
			java.util.function.BooleanSupplier fallback) {
		if (permission == null || permission.isEmpty()) {
			return false;
		}
		PermsSettings current = engine.settings();
		if (current.opBypass() && player.isOp()) {
			return true;
		}
		PermissionCheck check = engine.check(player.getUniqueId(), permission, resolved);
		if (check == PermissionCheck.TRUE) {
			return true;
		}
		if (check == PermissionCheck.FALSE) {
			return false;
		}
		return switch (current.unmappedPermissions()) {
			case "true" -> true;
			case "false" -> false;
			default -> fallback.getAsBoolean();
		};
	}
}
