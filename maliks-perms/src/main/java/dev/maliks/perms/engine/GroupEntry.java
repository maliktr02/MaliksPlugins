package dev.maliks.perms.engine;

import java.util.List;
import java.util.Set;

/** In-memory representation of a permission group. */
public record GroupEntry(String name, String displayName, int weight, String prefix, String suffix, Set<String> parents,
		List<StoredNode> nodes) {

	public GroupEntry {
		parents = parents == null ? Set.of() : Set.copyOf(parents);
		nodes = nodes == null ? List.of() : List.copyOf(nodes);
	}
}
