package dev.maliks.core.common.event;

import dev.maliks.api.MaliksEvents;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Asenkron, tip güvenli olay yolu.
 *
 * <p>
 * Dinleyiciler kendi iş parçacığında çalıştığı için bir dinleyicinin yavaş
 * olması diğerlerini etkilemez. Dinleyici istisnaları yutulmaz, loglanır.
 */
public final class SimpleEventBus implements MaliksEvents {

	private final Map<Class<?>, CopyOnWriteArrayList<Registration>> registrations = new ConcurrentHashMap<>();
	private final Executor executor;
	private final Logger logger;

	public SimpleEventBus(Executor executor, Logger logger) {
		this.executor = executor;
		this.logger = logger;
	}

	@Override
	public void publish(Object event) {
		if (event == null) {
			return;
		}
		List<Registration> targets = registrations.entrySet().stream().filter(entry -> entry.getKey().isInstance(event))
				.flatMap(entry -> entry.getValue().stream()).toList();
		if (targets.isEmpty()) {
			return;
		}
		executor.execute(() -> {
			for (Registration registration : targets) {
				if (!registration.active) {
					continue;
				}
				try {
					registration.handler.accept(event);
				} catch (Throwable throwable) {
					logger.log(Level.SEVERE,
							"Olay dinleyicisi hata verdi: " + event.getClass().getName() + " -> " + registration.owner,
							throwable);
				}
			}
		});
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> Subscription subscribe(Class<T> type, java.util.function.Consumer<T> handler) {
		Registration registration = new Registration((java.util.function.Consumer<Object>) handler, callerName());
		registrations.computeIfAbsent(type, ignored -> new CopyOnWriteArrayList<>()).add(registration);
		return () -> {
			registration.active = false;
			CopyOnWriteArrayList<Registration> list = registrations.get(type);
			if (list != null) {
				list.remove(registration);
			}
		};
	}

	private String callerName() {
		return StackWalker.getInstance().walk(stream -> stream.skip(3).findFirst()
				.map(frame -> frame.getClassName() + "#" + frame.getMethodName()).orElse("bilinmeyen"));
	}

	private static final class Registration {

		private final java.util.function.Consumer<Object> handler;
		private final String owner;
		private volatile boolean active = true;

		private Registration(java.util.function.Consumer<Object> handler, String owner) {
			this.handler = handler;
			this.owner = owner;
		}
	}
}
