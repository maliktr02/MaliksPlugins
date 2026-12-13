package dev.maliks.ac.api;

import java.util.List;
import java.util.UUID;

/**
 * Runtime view of the MaliksAC checks.
 *
 * <p>
 * Resolve it from the service registry from another module:
 *
 * <pre>{@code
 * AcService ac = api.services().find(AcService.class).orElse(null);
 * int reachLevel = ac == null ? 0 : ac.violations(uuid, CheckType.REACH);
 * }</pre>
 */
public interface AcService {

	/** Current TPS of the server, so consumers can judge lag. */
	double tps();

	/** Current violation level for one check. */
	int violations(UUID player, CheckType check);

	/** Recent violations of a player, newest first. */
	List<Violation> recentViolations(UUID player, int limit);

	/** Are staff alerts sent to this player? */
	boolean alertsEnabled(UUID player);

	/** Enables or disables staff alerts for one player. */
	void setAlertsEnabled(UUID player, boolean enabled);

	/** Forgets every violation level of a player. */
	void resetViolations(UUID player);
}
