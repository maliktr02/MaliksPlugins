package dev.maliks.perms.engine;

import java.util.List;

/** Ordered ladder of groups. */
public record TrackEntry(String name, List<String> groups) {

	public TrackEntry {
		groups = groups == null ? List.of() : List.copyOf(groups);
	}
}
