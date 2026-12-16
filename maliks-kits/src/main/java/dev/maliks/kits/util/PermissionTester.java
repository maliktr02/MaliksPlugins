package dev.maliks.kits.util;

import java.util.UUID;

/** Checks whether a player currently has a permission node. */
@FunctionalInterface
public interface PermissionTester {

	boolean has(UUID player, String node);
}
