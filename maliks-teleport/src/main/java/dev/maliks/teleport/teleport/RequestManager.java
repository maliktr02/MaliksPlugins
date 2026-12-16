package dev.maliks.teleport.teleport;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** In-memory pending {@code /tpa} and {@code /tpahere} requests. */
public final class RequestManager {

	public enum Type {
		/** The requester wants to teleport to the target. */
		TO_TARGET,
		/** The requester wants the target to teleport to them. */
		HERE
	}

	public record Request(UUID requester, UUID target, Type type, long createdAt, long expiresAt) {

		public boolean isExpired(long now) {
			return now >= expiresAt;
		}
	}

	public enum AddResult {
		ADDED, DUPLICATE, LIMIT_REACHED
	}

	private final Map<UUID, List<Request>> inbox = new ConcurrentHashMap<>();
	private final LongSupplier clock;

	public RequestManager() {
		this(System::currentTimeMillis);
	}

	public RequestManager(LongSupplier clock) {
		this.clock = clock;
	}

	public synchronized AddResult add(UUID requester, UUID target, Type type, int timeoutSeconds, int maxOutgoing) {
		long now = clock.getAsLong();
		purgeExpiredLocked(now);
		List<Request> requests = inbox.computeIfAbsent(target, key -> new ArrayList<>());
		for (Request existing : requests) {
			if (existing.requester().equals(requester)) {
				return AddResult.DUPLICATE;
			}
		}
		long outgoing = 0;
		for (List<Request> list : inbox.values()) {
			for (Request existing : list) {
				if (existing.requester().equals(requester)) {
					outgoing++;
				}
			}
		}
		if (outgoing >= maxOutgoing) {
			return AddResult.LIMIT_REACHED;
		}
		requests.add(new Request(requester, target, type, now, now + timeoutSeconds * 1000L));
		return AddResult.ADDED;
	}

	/** Most recent pending request for the target. */
	public synchronized Optional<Request> latest(UUID target) {
		purgeExpiredLocked(clock.getAsLong());
		List<Request> requests = inbox.get(target);
		if (requests == null || requests.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(requests.get(requests.size() - 1));
	}

	/** Pending request from a specific requester, regardless of order. */
	public synchronized Optional<Request> find(UUID target, UUID requester) {
		purgeExpiredLocked(clock.getAsLong());
		List<Request> requests = inbox.get(target);
		if (requests == null) {
			return Optional.empty();
		}
		for (int index = requests.size() - 1; index >= 0; index--) {
			Request request = requests.get(index);
			if (request.requester().equals(requester)) {
				return Optional.of(request);
			}
		}
		return Optional.empty();
	}

	/** Removes and returns a specific pending request. */
	public synchronized Optional<Request> remove(UUID target, UUID requester) {
		purgeExpiredLocked(clock.getAsLong());
		List<Request> requests = inbox.get(target);
		if (requests == null) {
			return Optional.empty();
		}
		for (int index = requests.size() - 1; index >= 0; index--) {
			Request request = requests.get(index);
			if (request.requester().equals(requester)) {
				requests.remove(index);
				cleanUp(target, requests);
				return Optional.of(request);
			}
		}
		return Optional.empty();
	}

	/** Removes and returns the most recent pending request. */
	public synchronized Optional<Request> removeLatest(UUID target) {
		purgeExpiredLocked(clock.getAsLong());
		List<Request> requests = inbox.get(target);
		if (requests == null || requests.isEmpty()) {
			return Optional.empty();
		}
		Request request = requests.remove(requests.size() - 1);
		cleanUp(target, requests);
		return Optional.of(request);
	}

	public synchronized List<Request> inbox(UUID target) {
		purgeExpiredLocked(clock.getAsLong());
		List<Request> requests = inbox.get(target);
		return requests == null ? List.of() : List.copyOf(requests);
	}

	/** Removes every request sent by or addressed to the player. */
	public synchronized void removePlayer(UUID player) {
		inbox.remove(player);
		for (Map.Entry<UUID, List<Request>> entry : inbox.entrySet()) {
			entry.getValue().removeIf(request -> request.requester().equals(player));
		}
		inbox.entrySet().removeIf(entry -> entry.getValue().isEmpty());
	}

	/** Removes expired requests and returns how many were dropped. */
	public synchronized int purgeExpired() {
		return purgeExpiredLocked(clock.getAsLong());
	}

	private int purgeExpiredLocked(long now) {
		int removed = 0;
		for (Map.Entry<UUID, List<Request>> entry : inbox.entrySet()) {
			List<Request> requests = entry.getValue();
			int before = requests.size();
			requests.removeIf(request -> request.isExpired(now));
			removed += before - requests.size();
		}
		inbox.entrySet().removeIf(entry -> entry.getValue().isEmpty());
		return removed;
	}

	private void cleanUp(UUID target, List<Request> requests) {
		if (requests.isEmpty()) {
			inbox.remove(target);
		}
	}
}
