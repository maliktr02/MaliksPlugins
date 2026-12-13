package dev.maliks.ac.config;

import dev.maliks.api.moderation.PunishmentType;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * MaliksAC configuration.
 *
 * @param enabled
 *            run the checks at all
 * @param disabledWorlds
 *            lower-case world names where nothing is checked
 * @param reach
 *            reach settings
 * @param attackRate
 *            clicks-per-second settings
 * @param killaura
 *            multi-target settings
 * @param speed
 *            horizontal movement settings
 * @param violations
 *            decay, alert and optional auto-punish settings
 */
public record AcSettings(boolean enabled, List<String> disabledWorlds, ReachSettings reach,
		AttackRateSettings attackRate, KillauraSettings killaura, SpeedSettings speed, ViolationSettings violations) {

	public static AcSettings load(FileConfiguration config) {
		ReachSettings reach = new ReachSettings(config.getBoolean("checks.reach.enabled", true),
				Math.max(2.0, config.getDouble("checks.reach.max-reach", 3.1)),
				Math.max(0.0, config.getDouble("checks.reach.ping-tolerance-per-ms", 0.002)),
				Math.max(0.0, config.getDouble("checks.reach.max-ping-tolerance", 0.6)),
				config.getBoolean("checks.reach.cancel", false));

		AttackRateSettings attackRate = new AttackRateSettings(config.getBoolean("checks.attack-rate.enabled", true),
				Math.max(1, config.getInt("checks.attack-rate.max-cps", 18)),
				Math.max(100, config.getInt("checks.attack-rate.window-ms", 1000)),
				config.getBoolean("checks.attack-rate.cancel", false));

		KillauraSettings killaura = new KillauraSettings(config.getBoolean("checks.killaura.enabled", true),
				Math.max(2, config.getInt("checks.killaura.max-targets", 4)),
				Math.max(100, config.getInt("checks.killaura.window-ms", 400)),
				config.getBoolean("checks.killaura.cancel", false));

		SpeedSettings speed = new SpeedSettings(config.getBoolean("checks.speed.enabled", true),
				Math.max(0.1, config.getDouble("checks.speed.max-blocks-per-tick", 0.9)),
				Math.max(1, config.getInt("checks.speed.min-consecutive-moves", 10)),
				config.getBoolean("checks.speed.setback", false));

		PunishmentType autoType;
		try {
			autoType = PunishmentType
					.valueOf(config.getString("violations.auto-punish.type", "BAN").toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			autoType = PunishmentType.BAN;
		}
		ViolationSettings violations = new ViolationSettings(Math.max(1, config.getInt("violations.decay-seconds", 60)),
				Math.max(2, config.getInt("violations.auto-punish.after", 5)),
				config.getBoolean("violations.auto-punish.enabled", false), autoType,
				Math.max(0, config.getInt("violations.auto-punish.duration-minutes", 10080)),
				config.getString("violations.auto-punish.reason", "MaliksAC: {check}"));

		return new AcSettings(config.getBoolean("checks.enabled", true),
				config.getStringList("checks.disabled-worlds").stream().filter(name -> name != null)
						.map(name -> name.toLowerCase(Locale.ROOT)).toList(),
				reach, attackRate, killaura, speed, violations);
	}

	/**
	 * Reach settings.
	 *
	 * @param enabled
	 *            check the hit distance
	 * @param maxReach
	 *            allowed distance from the eye to the target box
	 * @param pingTolerancePerMs
	 *            extra blocks granted per millisecond of ping
	 * @param maxPingTolerance
	 *            upper bound for the ping allowance
	 * @param cancel
	 *            cancel the damage event when the check fires
	 */
	public record ReachSettings(boolean enabled, double maxReach, double pingTolerancePerMs, double maxPingTolerance,
			boolean cancel) {
	}

	/**
	 * Attack rate settings.
	 *
	 * @param enabled
	 *            check attacks per second
	 * @param maxCps
	 *            attacks allowed inside the window
	 * @param windowMs
	 *            sliding window length
	 * @param cancel
	 *            cancel the damage event when the check fires
	 */
	public record AttackRateSettings(boolean enabled, int maxCps, int windowMs, boolean cancel) {
	}

	/**
	 * Multi-target settings.
	 *
	 * @param enabled
	 *            check for several targets in a short window
	 * @param maxTargets
	 *            distinct targets allowed inside the window
	 * @param windowMs
	 *            sliding window length
	 * @param cancel
	 *            cancel the damage event when the check fires
	 */
	public record KillauraSettings(boolean enabled, int maxTargets, int windowMs, boolean cancel) {
	}

	/**
	 * Speed settings.
	 *
	 * @param enabled
	 *            check horizontal movement
	 * @param maxBlocksPerTick
	 *            allowed horizontal distance per move event
	 * @param minConsecutiveMoves
	 *            consecutive overspeed moves before a flag
	 * @param setback
	 *            teleport the player back to the last safe spot
	 */
	public record SpeedSettings(boolean enabled, double maxBlocksPerTick, int minConsecutiveMoves, boolean setback) {
	}

	/**
	 * Violation and auto-punish settings.
	 *
	 * @param decaySeconds
	 *            idle seconds before a level drops to zero
	 * @param autoPunishAfter
	 *            level that triggers the optional punishment
	 * @param autoPunish
	 *            apply a punishment through MaliksModeration
	 * @param autoPunishType
	 *            punishment type
	 * @param autoPunishDurationMinutes
	 *            duration; zero means permanent
	 * @param autoPunishReason
	 *            reason template; {@code {check}} and {@code {level}} are replaced
	 */
	public record ViolationSettings(int decaySeconds, int autoPunishAfter, boolean autoPunish,
			PunishmentType autoPunishType, int autoPunishDurationMinutes, String autoPunishReason) {
	}
}
