package dev.maliks.api.perms;

/**
 * Result of evaluating a permission.
 *
 * <p>
 * {@link #UNDEFINED} means the player has no matching node; the caller decides
 * what to do with unmapped permissions.
 */
public enum PermissionCheck {
	TRUE, FALSE, UNDEFINED
}
