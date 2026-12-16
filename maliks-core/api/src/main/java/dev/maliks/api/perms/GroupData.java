package dev.maliks.api.perms;

import java.util.Set;

/**
 * Immutable view of a permission group.
 *
 * @param name
 *            group name (lower-cased identifier)
 * @param displayName
 *            display name shown in listings
 * @param weight
 *            higher weights win when resolving prefixes and suffixes
 * @param prefix
 *            chat prefix, or {@code null}
 * @param suffix
 *            chat suffix, or {@code null}
 * @param parents
 *            directly inherited group names
 */
public record GroupData(String name, String displayName, int weight, String prefix, String suffix,
		Set<String> parents) {

	public GroupData {
		parents = parents == null ? Set.of() : Set.copyOf(parents);
	}
}
