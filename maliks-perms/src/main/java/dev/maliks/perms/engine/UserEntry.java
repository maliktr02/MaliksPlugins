package dev.maliks.perms.engine;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** In-memory representation of a player. */
public record UserEntry(UUID uuid, String username, String primaryGroup, Set<String> groups, List<StoredNode> nodes) {

	public UserEntry {
		groups = groups == null ? Set.of() : Set.copyOf(groups);
		nodes = nodes == null ? List.of() : List.copyOf(nodes);
	}
}
