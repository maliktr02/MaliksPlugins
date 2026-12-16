package dev.maliks.perms.engine;

import java.util.Map;
import java.util.UUID;

/** Immutable point-in-time view of all permission data. */
public record PermsSnapshot(Map<String, GroupEntry> groups, Map<UUID, UserEntry> users,
		Map<String, TrackEntry> tracks) {

	public PermsSnapshot {
		groups = Map.copyOf(groups);
		users = Map.copyOf(users);
		tracks = Map.copyOf(tracks);
	}

	public static PermsSnapshot empty() {
		return new PermsSnapshot(Map.of(), Map.of(), Map.of());
	}
}
