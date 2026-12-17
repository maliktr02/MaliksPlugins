package dev.maliks.audit.log;

import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditService;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.config.AuditSettings;
import dev.maliks.audit.storage.AuditRepository;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Buffers audit records in memory and writes them to the database in batches.
 *
 * <p>
 * {@link #record(AuditEvent)} is called from the main thread, from Paper's
 * async chat thread and from the Core event bus, so all queue access is
 * synchronised. When the queue is full the oldest record is dropped; audit data
 * must never bring the server down or stall the game loop.
 */
public final class AuditRecorder implements AuditService {

	private final AuditRepository repository;
	private final Logger logger;
	private volatile AuditSettings settings;
	private final Deque<AuditEvent> events = new ArrayDeque<>();
	private final Deque<BlockChange> blocks = new ArrayDeque<>();
	private int size;
	private long dropped;

	public AuditRecorder(AuditRepository repository, AuditSettings settings, Logger logger) {
		this.repository = repository;
		this.settings = settings;
		this.logger = logger;
	}

	/** Applies a reloaded configuration to the running recorder. */
	public void updateSettings(AuditSettings settings) {
		this.settings = settings;
	}

	@Override
	public void record(AuditEvent event) {
		if (event == null || !settings.logs(event.type())) {
			return;
		}
		synchronized (this) {
			enqueue(event);
		}
	}

	/** Buffers one block change when block logging is enabled. */
	public void recordBlock(BlockChange change) {
		if (change == null) {
			return;
		}
		AuditType toggle = BlockChange.BREAK.equals(change.action()) ? AuditType.BLOCK_BREAK : AuditType.BLOCK_PLACE;
		if (!settings.logs(toggle)) {
			return;
		}
		synchronized (this) {
			enqueue(change);
		}
	}

	/**
	 * Writes one batch of every kind to storage. Returns a future that completes
	 * when the batch is durably stored (or has failed and been logged).
	 */
	public CompletableFuture<Void> flush() {
		List<AuditEvent> eventBatch;
		List<BlockChange> blockBatch;
		long droppedNow;
		synchronized (this) {
			eventBatch = drain(events, settings.batchSize());
			blockBatch = drain(blocks, settings.batchSize());
			size -= eventBatch.size() + blockBatch.size();
			droppedNow = dropped;
			dropped = 0L;
		}
		if (droppedNow > 0L) {
			logger.warning("Audit queue was full; dropped " + droppedNow + " records.");
		}
		return CompletableFuture.allOf(repository.insertEvents(eventBatch), repository.insertBlocks(blockBatch));
	}

	/** Queue length; used by tests and diagnostics. */
	public int queued() {
		synchronized (this) {
			return size;
		}
	}

	/**
	 * Drains every queued record during shutdown. Each batch waits at most five
	 * seconds; a stuck database must not hang the server stop.
	 */
	public void flushBlocking() {
		while (true) {
			synchronized (this) {
				if (size == 0) {
					return;
				}
			}
			try {
				flush().get(5L, TimeUnit.SECONDS);
			} catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				return;
			} catch (Exception exception) {
				logger.log(Level.WARNING, "Audit records could not be written while disabling", exception);
				return;
			}
		}
	}

	private void enqueue(AuditEvent event) {
		if (!reserve()) {
			return;
		}
		events.addLast(event);
	}

	private void enqueue(BlockChange change) {
		if (!reserve()) {
			return;
		}
		blocks.addLast(change);
	}

	/** Reserves one slot, dropping the oldest record when the queue is full. */
	private boolean reserve() {
		int capacity = settings.queueCapacity();
		if (size >= capacity) {
			if (!events.isEmpty()) {
				events.removeFirst();
			} else if (!blocks.isEmpty()) {
				blocks.removeFirst();
			} else {
				return false;
			}
			dropped++;
			return true;
		}
		size++;
		return true;
	}

	private static <T> List<T> drain(Deque<T> queue, int max) {
		List<T> drained = new ArrayList<>(Math.min(max, queue.size()));
		for (int index = 0; index < max && !queue.isEmpty(); index++) {
			drained.add(queue.removeFirst());
		}
		return drained;
	}
}
