package dev.maliks.api.audit;

import java.util.Optional;

/**
 * The suite's single audit log target.
 *
 * <p>
 * MaliksAudit provides the implementation. Other modules look the service up
 * through {@code api.services().find(AuditService.class)} and fall back to
 * {@link #noop()} when MaliksAudit is not installed, so recording is always
 * optional and never a hard dependency.
 *
 * <p>
 * Implementations must never block the calling thread and never throw:
 * {@link #record(AuditEvent)} is fire-and-forget.
 */
public interface AuditService {

	/** Buffers the event for batched storage. Never throws, never blocks. */
	void record(AuditEvent event);

	/** The service to use when MaliksAudit is absent. */
	static AuditService noop() {
		return event -> {
		};
	}

	/**
	 * Finds the registered implementation or returns {@link #noop()}.
	 *
	 * @param services
	 *            Core's service registry, {@code api.services()}
	 */
	static AuditService findOrNoop(dev.maliks.api.MaliksServices services) {
		return Optional.ofNullable(services).flatMap(registry -> registry.find(AuditService.class))
				.orElseGet(AuditService::noop);
	}
}
