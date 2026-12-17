package dev.maliks.api.afk;

import java.util.Optional;
import java.util.UUID;

/**
 * Suite-wide view of who is currently away from keyboard.
 *
 * <p>
 * MaliksAFK provides the implementation. Other modules look the service up
 * through {@code api.services().find(AfkService.class)} or use
 * {@link #findOrNoop(dev.maliks.api.MaliksServices)}, so a missing MaliksAFK
 * never breaks a consumer — every player simply counts as active.
 *
 * <p>
 * Typical consumers are teleport requests (skip AFK targets), mail notices
 * (deliver quietly) and scoreboard layouts (show an away badge). All methods
 * are synchronous, cheap and never throw.
 */
public interface AfkService {

	/** True while the player is away; false for unknown or offline players. */
	boolean isAfk(UUID player);

	/** The service to use when MaliksAFK is absent. */
	static AfkService noop() {
		return player -> false;
	}

	/**
	 * Finds the registered implementation or returns {@link #noop()}.
	 *
	 * @param services
	 *            Core's service registry, {@code api.services()}
	 */
	static AfkService findOrNoop(dev.maliks.api.MaliksServices services) {
		return Optional.ofNullable(services).flatMap(registry -> registry.find(AfkService.class))
				.orElseGet(AfkService::noop);
	}
}
