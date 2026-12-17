package dev.maliks.scoreboard.sidebar;

import dev.maliks.api.perms.PermsService;
import dev.maliks.scoreboard.MaliksScoreboardPlugin;
import dev.maliks.scoreboard.config.ScoreboardSettings;
import dev.maliks.scoreboard.config.ScoreboardSettings.Line;
import dev.maliks.scoreboard.text.SidebarPlaceholders;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Owns one personal scoreboard per tracked player and paints the sidebar on it.
 *
 * <p>
 * The personal board is deliberate: sidebar lines differ per player, so they
 * cannot live on the shared main board. MaliksTab notices the board switch on
 * its next refresh and recreates its name-tag teams there, so tab prefixes and
 * sidebars coexist without either module knowing about the other.
 */
public final class SidebarService {

	private static final String OBJECTIVE_NAME = "maliks";
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);

	private final MaliksScoreboardPlugin plugin;
	private final Map<UUID, Objective> objectives = new ConcurrentHashMap<>();
	private final Map<UUID, Integer> paintedLines = new ConcurrentHashMap<>();
	private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();
	private long step;

	public SidebarService(MaliksScoreboardPlugin plugin) {
		this.plugin = plugin;
	}

	// ------------------------------------------------------------- life cycle

	/** Gives the player their board and first paint. Main thread only. */
	public void provision(Player player) {
		if (!plugin.settings().enabled()) {
			return;
		}
		detach(player);
		Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
		Objective objective = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY,
				plugin.parseMini(plugin.settings().title()));
		objective.setDisplaySlot(DisplaySlot.SIDEBAR);
		player.setScoreboard(board);
		objectives.put(player.getUniqueId(), objective);
		hidden.remove(player.getUniqueId());
		paint(player);
	}

	/** Returns the player to the main board and forgets their sidebar. */
	public void detach(Player player) {
		objectives.remove(player.getUniqueId());
		paintedLines.remove(player.getUniqueId());
		hidden.remove(player.getUniqueId());
		if (!player.getScoreboard().equals(Bukkit.getScoreboardManager().getMainScoreboard())) {
			player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
		}
	}

	/** Forgets everything about a quitting player. */
	public void forget(UUID player) {
		objectives.remove(player);
		paintedLines.remove(player);
		hidden.remove(player);
		plugin.values().forget(player);
	}

	/** Re-provisions every online player after a reload. Main thread only. */
	public void reloadAll() {
		objectives.clear();
		paintedLines.clear();
		hidden.clear();
		for (Player player : Bukkit.getOnlinePlayers()) {
			provision(player);
		}
	}

	/** Restores every tracked player to the main board on disable. */
	public void disable() {
		for (Player player : Bukkit.getOnlinePlayers()) {
			detach(player);
		}
		objectives.clear();
		paintedLines.clear();
		hidden.clear();
	}

	// ---------------------------------------------------------------- control

	/** Hides or shows the sidebar; false when the module is disabled. */
	public boolean toggle(Player player) {
		Objective objective = objectives.get(player.getUniqueId());
		if (objective == null) {
			return false;
		}
		if (hidden.remove(player.getUniqueId())) {
			objective.setDisplaySlot(DisplaySlot.SIDEBAR);
			paint(player);
		} else {
			objective.getScoreboard().clearSlot(DisplaySlot.SIDEBAR);
			hidden.add(player.getUniqueId());
		}
		return true;
	}

	/** True when the sidebar currently occupies the sidebar slot. */
	public boolean isVisible(Player player) {
		return objectives.containsKey(player.getUniqueId()) && !hidden.contains(player.getUniqueId());
	}

	// ----------------------------------------------------------------- paint

	/** Advances animation, repaints every visible sidebar, refreshes values. */
	public void refreshAll() {
		step++;
		for (Player player : Bukkit.getOnlinePlayers()) {
			if (objectives.containsKey(player.getUniqueId())) {
				paint(player);
			}
		}
		List<Player> tracked = Bukkit.getOnlinePlayers().stream()
				.filter(player -> objectives.containsKey(player.getUniqueId())).collect(Collectors.toList());
		if (!tracked.isEmpty()) {
			plugin.api().scheduler().runAsync(() -> plugin.values().refresh(tracked,
					player -> framesOf(plugin.settings().layoutFor(groupOf(player)))));
		}
	}

	private void paint(Player player) {
		Objective objective = objectives.get(player.getUniqueId());
		if (objective == null || hidden.contains(player.getUniqueId())) {
			return;
		}
		ScoreboardSettings settings = plugin.settings();
		List<Line> layout = settings.layoutFor(groupOf(player));
		Map<String, String> values = builtins(player);
		values.putAll(plugin.values().values(player.getUniqueId()));

		int size = layout.size();
		for (int index = 0; index < size; index++) {
			String text = SidebarPlaceholders.apply(layout.get(index).frameAt(step), values);
			Score score = objective.getScore(entry(index));
			score.setScore(size - index);
			score.customName(plugin.parseMini(text));
			score.numberFormat(NumberFormat.blank());
		}
		int previous = paintedLines.getOrDefault(player.getUniqueId(), 0);
		for (int index = size; index < previous; index++) {
			Score stale = objective.getScore(entry(index));
			if (stale.isScoreSet()) {
				stale.resetScore();
			}
		}
		paintedLines.put(player.getUniqueId(), size);
	}

	private Map<String, String> builtins(Player player) {
		Map<String, String> values = new HashMap<>();
		values.put("balance", "-");
		values.put("players", Integer.toString(Bukkit.getOnlinePlayers().size()));
		values.put("max_players", Integer.toString(Bukkit.getMaxPlayers()));
		values.put("ping", Integer.toString(player.getPing()));
		values.put("world", player.getWorld().getName());
		values.put("tps", String.format(Locale.US, "%.0f", Bukkit.getTPS()[0]));
		long time = player.getWorld().getTime();
		values.put("time", String.format(Locale.US, "%02d:%02d", (time / 1000 + 6) % 24, time % 1000 * 60 / 1000));
		values.put("date", LocalDate.now().format(DATE));
		values.put("group", groupOf(player));
		return values;
	}

	private String groupOf(Player player) {
		PermsService perms = plugin.perms();
		return perms == null ? "default" : perms.primaryGroup(player.getUniqueId());
	}

	private static List<String> framesOf(List<Line> layout) {
		List<String> frames = new ArrayList<>();
		for (Line line : layout) {
			frames.addAll(line.frames());
		}
		return frames;
	}

	/** Unique invisible entry strings, one per sidebar row. */
	private static String entry(int index) {
		return "\u00A7r".repeat(index + 1);
	}
}
