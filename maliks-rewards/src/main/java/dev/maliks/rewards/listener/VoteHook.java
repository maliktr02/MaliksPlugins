package dev.maliks.rewards.listener;

import dev.maliks.rewards.MaliksRewardsPlugin;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/**
 * Optional NuVotifier bridge.
 *
 * <p>
 * NuVotifier is not a compile dependency. The event class is loaded
 * reflectively; when NuVotifier is absent the hook does nothing. A vote adds
 * progress to the {@code vote} objective, so vote rewards use the same quest
 * pipeline as every other objective.
 */
public final class VoteHook implements Listener {

	private static final String EVENT_CLASS = "com.vexsoftware.votifier.event.VotifierEvent";

	private final MaliksRewardsPlugin plugin;

	private VoteHook(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	/** Registers the hook when NuVotifier is installed. Returns true on success. */
	@SuppressWarnings("unchecked")
	public static boolean register(MaliksRewardsPlugin plugin, Plugin votifier) {
		if (votifier == null) {
			return false;
		}
		try {
			Class<?> raw = Class.forName(EVENT_CLASS, false, VoteHook.class.getClassLoader());
			if (!Event.class.isAssignableFrom(raw)) {
				return false;
			}
			Class<? extends Event> eventClass = (Class<? extends Event>) raw;
			VoteHook hook = new VoteHook(plugin);
			Bukkit.getPluginManager().registerEvent(eventClass, hook, EventPriority.NORMAL, (listener, event) -> {
				try {
					hook.handle(event);
				} catch (ReflectiveOperationException exception) {
					plugin.getLogger().warning("Could not read a NuVotifier vote event: " + exception.getMessage());
				}
			}, plugin);
			return true;
		} catch (ClassNotFoundException | LinkageError exception) {
			return false;
		}
	}

	private void handle(Event event) throws ReflectiveOperationException {
		Method getVote = event.getClass().getMethod("getVote");
		Object vote = getVote.invoke(event);
		if (vote == null) {
			return;
		}
		Method getUsername = vote.getClass().getMethod("getUsername");
		Object rawName = getUsername.invoke(vote);
		if (rawName == null) {
			return;
		}
		Player player = Bukkit.getPlayerExact(rawName.toString());
		if (player == null) {
			return;
		}
		plugin.addObjectiveProgress(player, "vote", 1);
	}
}
