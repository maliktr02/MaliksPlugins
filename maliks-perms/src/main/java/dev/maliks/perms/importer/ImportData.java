package dev.maliks.perms.importer;

import dev.maliks.perms.engine.StoredNode;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Data transferred from an external permissions plugin. */
public record ImportData(List<ImportedGroup> groups, List<ImportedUser> users) {

	public ImportData {
		groups = groups == null ? List.of() : List.copyOf(groups);
		users = users == null ? List.of() : List.copyOf(users);
	}

	public record ImportedGroup(String name, String displayName, int weight, String prefix, String suffix,
			Set<String> parents, List<StoredNode> nodes) {

		public ImportedGroup {
			parents = parents == null ? Set.of() : Set.copyOf(parents);
			nodes = nodes == null ? List.of() : List.copyOf(nodes);
		}
	}

	public record ImportedUser(UUID uuid, String username, String primaryGroup, Set<String> groups,
			List<StoredNode> nodes) {

		public ImportedUser {
			groups = groups == null ? Set.of() : Set.copyOf(groups);
			nodes = nodes == null ? List.of() : List.copyOf(nodes);
		}
	}
}
