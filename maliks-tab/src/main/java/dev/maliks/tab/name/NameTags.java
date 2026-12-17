package dev.maliks.tab.name;

import dev.maliks.tab.config.TabSettings.NameGroup;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Applies group prefixes and suffixes with scoreboard teams.
 *
 * <p>
 * Every client renders the viewer's scoreboard teams in the tab list, so one
 * team per group is enough to prefix names without any protocol hacks. Players
 * end up on the team on <em>every</em> online viewer's scoreboard, which also
 * keeps sidebar plugins with their own scoreboards and objectives untouched.
 *
 * <p>
 * All methods must run on the main thread.
 */
public final class NameTags {

	/** Boards we created teams on, with the applied prefix/suffix per team. */
	private final Map<Scoreboard, Map<String, String[]>> applied = new IdentityHashMap<>();

	/**
	 * Reconciles teams and membership for the given players.
	 *
	 * @param players
	 *            every online player
	 * @param groupOf
	 *            resolves the group id a player belongs to
	 * @param miniParse
	 *            renders a MiniMessage string into a component
	 * @param groups
	 *            the configured groups, in configuration order
	 */
	public void refresh(Collection<? extends Player> players, Function<Player, Optional<String>> groupOf,
			Function<String, Component> miniParse, List<NameGroup> groups) {
		Map<String, NameGroup> byId = new HashMap<>();
		Map<String, String> teamNames = new HashMap<>();
		for (int index = 0; index < groups.size(); index++) {
			byId.put(groups.get(index).id(), groups.get(index));
			teamNames.put(groups.get(index).id(), GroupResolver.teamName(index));
		}

		Map<String, String> targetTeamByName = new HashMap<>();
		Set<String> neededTeams = new HashSet<>();
		for (Player player : players) {
			Optional<String> group = groupOf.apply(player);
			if (group.isEmpty()) {
				continue;
			}
			String teamName = teamNames.get(group.get());
			if (teamName == null) {
				continue;
			}
			targetTeamByName.put(player.getName(), teamName);
			neededTeams.add(teamName);
		}

		Set<Scoreboard> boards = new HashSet<>();
		for (Player viewer : players) {
			Scoreboard board = viewer.getScoreboard();
			if (board != null) {
				boards.add(board);
			}
		}
		Set<Scoreboard> all = new HashSet<>(boards);
		all.addAll(applied.keySet());

		for (Scoreboard board : all) {
			Map<String, String[]> boardTeams = applied.computeIfAbsent(board, key -> new HashMap<>());
			for (String teamName : neededTeams) {
				ensureTeam(board, boardTeams, teamName, groupByTeamName(teamName, byId, teamNames), miniParse);
			}
		}

		for (Player player : players) {
			String wanted = targetTeamByName.get(player.getName());
			for (Scoreboard board : all) {
				Map<String, String[]> boardTeams = applied.get(board);
				if (boardTeams == null) {
					continue;
				}
				Team current = board.getEntryTeam(player.getName());
				if (current != null && !boardTeams.containsKey(current.getName())) {
					continue; // not one of ours, never touch it
				}
				Team target = wanted == null ? null : board.getTeam(wanted);
				if (target == null || current == target) {
					if (target == null && current != null) {
						current.removeEntry(player.getName());
					}
					continue;
				}
				if (current != null) {
					current.removeEntry(player.getName());
				}
				target.addEntry(player.getName());
			}
		}
		applied.keySet().retainAll(boards); // boards nobody views are gone
	}

	/** Removes a quit player's entries from every board we touched. */
	public void forget(String playerName) {
		for (Map.Entry<Scoreboard, Map<String, String[]>> board : applied.entrySet()) {
			for (String teamName : board.getValue().keySet()) {
				Team team = board.getKey().getTeam(teamName);
				if (team != null) {
					team.removeEntry(playerName);
				}
			}
		}
	}

	/** Deletes every team we created and forgets all boards. */
	public void clear() {
		for (Map.Entry<Scoreboard, Map<String, String[]>> board : applied.entrySet()) {
			for (String teamName : board.getValue().keySet()) {
				Team team = board.getKey().getTeam(teamName);
				if (team != null) {
					team.unregister();
				}
			}
		}
		applied.clear();
	}

	private static NameGroup groupByTeamName(String teamName, Map<String, NameGroup> byId,
			Map<String, String> teamNames) {
		for (Map.Entry<String, String> entry : teamNames.entrySet()) {
			if (entry.getValue().equals(teamName)) {
				return byId.get(entry.getKey());
			}
		}
		throw new IllegalStateException("unknown team " + teamName);
	}

	private void ensureTeam(Scoreboard board, Map<String, String[]> boardTeams, String teamName, NameGroup group,
			Function<String, Component> miniParse) {
		String[] state = boardTeams.get(teamName);
		String wanted = group.prefix() + "\u0000" + group.suffix();
		Team team = board.getTeam(teamName);
		if (team == null) {
			team = board.registerNewTeam(teamName);
			state = null;
		}
		if (state != null && wanted.equals(state[0])) {
			return; // same decoration already applied
		}
		team.prefix(miniParse.apply(group.prefix()));
		team.suffix(miniParse.apply(group.suffix()));
		boardTeams.put(teamName, new String[]{wanted});
	}
}
