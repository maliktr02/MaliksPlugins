package dev.maliks.npc.config;

import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 */
public final class NpcSettings {

	/** Which click triggers an NPC. */
	public enum Trigger {
		/** Either click works. */
		ANY,
		/** Only left click. */
		LEFT,
		/** Only right click. */
		RIGHT
	}

	private final Trigger trigger;
	private final long cooldownMillis;
	private final boolean hologram;
	private final boolean arms;

	private NpcSettings(Trigger trigger, long cooldownMillis, boolean hologram, boolean arms) {
		this.trigger = trigger;
		this.cooldownMillis = cooldownMillis;
		this.hologram = hologram;
		this.arms = arms;
	}

	/** Reads and clamps the module configuration. */
	public static NpcSettings load(ConfigurationSection config) {
		Trigger trigger = readTrigger(config.getString("interaction.trigger", "any"));
		long cooldown = Math.max(0, config.getLong("interaction.cooldown-seconds", 1));
		boolean hologram = config.getBoolean("npc.hologram", true);
		boolean arms = config.getBoolean("npc.arms", true);
		return new NpcSettings(trigger, cooldown * 1000L, hologram, arms);
	}

	/** Which click triggers an NPC. */
	public Trigger trigger() {
		return trigger;
	}

	/** Minimum time between two triggers of the same NPC by one player. */
	public long cooldownMillis() {
		return cooldownMillis;
	}

	/** True when the name shows as a floating hologram. */
	public boolean hologram() {
		return hologram;
	}

	/** True when armour stands get visible arms. */
	public boolean arms() {
		return arms;
	}

	private static Trigger readTrigger(String value) {
		if (value == null) {
			return Trigger.ANY;
		}
		return switch (value.toLowerCase(Locale.ROOT)) {
			case "left" -> Trigger.LEFT;
			case "right" -> Trigger.RIGHT;
			default -> Trigger.ANY;
		};
	}
}
