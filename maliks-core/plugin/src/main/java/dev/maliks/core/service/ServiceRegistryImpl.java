package dev.maliks.core.service;

import dev.maliks.api.MaliksServices;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link MaliksServices} uygulaması; sınıf anahtarlı, iş parçacığı güvenli
 * kayıt defteri.
 */
public final class ServiceRegistryImpl implements MaliksServices {

	private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

	@Override
	public <T> void register(Class<T> type, T service) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(service, "service");
		services.put(type, service);
	}

	@Override
	public <T> void unregister(Class<T> type) {
		services.remove(type);
	}

	@Override
	public <T> Optional<T> find(Class<T> type) {
		return Optional.ofNullable(type).map(services::get).map(type::cast);
	}

	@Override
	public boolean isRegistered(Class<?> type) {
		return services.containsKey(type);
	}
}
