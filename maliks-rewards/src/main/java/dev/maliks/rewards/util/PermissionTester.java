package dev.maliks.rewards.util;

import java.util.UUID;

/** Decides whether a player holds a permission node without touching Bukkit. */
@FunctionalInterface
public interface PermissionTester {

	boolean has(UUID player, String permission);

	/** Returns {@code true} when the node is empty; otherwise asks the tester. */
	static boolean allows(PermissionTester tester, UUID player, String permission) {
		if (permission == null || permission.isBlank()) {
			return true;
		}
		return tester != null && tester.has(player, permission);
	}
}
