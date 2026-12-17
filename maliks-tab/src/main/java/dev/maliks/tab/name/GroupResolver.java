package dev.maliks.tab.name;

import dev.maliks.tab.config.TabSettings.NameGroup;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Maps a player to one of the configured tab groups.
 *
 * <p>
 * Matching order: the MaliksPerms primary group (when available) is compared
 * with the configured ids case-insensitively; otherwise the first group in
 * configuration order whose {@code maliks.tab.group.<id>} node the player has
 * wins; failing both, the group named {@code default} applies when present.
 */
public final class GroupResolver {

	private final List<NameGroup> groups;
	private final boolean hasDefault;

	public GroupResolver(List<NameGroup> groups) {
		this.groups = List.copyOf(groups);
		this.hasDefault = this.groups.stream().anyMatch(group -> group.id().equals("default"));
	}

	/**
	 * Resolves the group id for a player.
	 *
	 * @param playerId
	 *            the player uuid, used for the primary-group lookup
	 * @param permission
	 *            tests whether the player has a permission node
	 * @param primaryGroup
	 *            the MaliksPerms primary group, or {@code null} when no permissions
	 *            module is installed
	 */
	public Optional<String> resolve(UUID playerId, Predicate<String> permission, String primaryGroup) {
		if (primaryGroup != null) {
			String wanted = primaryGroup.toLowerCase(Locale.ROOT);
			for (NameGroup group : groups) {
				if (group.id().equals(wanted)) {
					return Optional.of(group.id());
				}
			}
		}
		for (NameGroup group : groups) {
			if (permission.test("maliks.tab.group." + group.id())) {
				return Optional.of(group.id());
			}
		}
		return hasDefault ? Optional.of("default") : Optional.empty();
	}

	/** The group definition for an id. */
	public Optional<NameGroup> group(String id) {
		return groups.stream().filter(group -> group.id().equals(id)).findFirst();
	}

	/** Stable, client-friendly team name for a group position. */
	public static String teamName(int groupIndex) {
		return "mt" + groupIndex;
	}
}
