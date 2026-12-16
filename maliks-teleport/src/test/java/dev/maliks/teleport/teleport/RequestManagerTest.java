package dev.maliks.teleport.teleport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RequestManagerTest {

	@Test
	void addsRequestsAndRejectsDuplicatesAndOverflow() {
		RequestManager requests = new RequestManager(() -> 1_000L);
		UUID sender = UUID.randomUUID();
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		UUID third = UUID.randomUUID();

		assertThat(requests.add(sender, first, RequestManager.Type.TO_TARGET, 60, 2))
				.isEqualTo(RequestManager.AddResult.ADDED);
		assertThat(requests.add(sender, first, RequestManager.Type.HERE, 60, 2))
				.isEqualTo(RequestManager.AddResult.DUPLICATE);
		assertThat(requests.add(sender, second, RequestManager.Type.HERE, 60, 2))
				.isEqualTo(RequestManager.AddResult.ADDED);
		assertThat(requests.add(sender, third, RequestManager.Type.TO_TARGET, 60, 2))
				.isEqualTo(RequestManager.AddResult.LIMIT_REACHED);
		assertThat(requests.inbox(first)).hasSize(1);
		assertThat(requests.latest(first)).isPresent();
		assertThat(requests.latest(first).orElseThrow().requester()).isEqualTo(sender);
	}

	@Test
	void expiredRequestsAreDropped() {
		AtomicLong now = new AtomicLong(1_000L);
		RequestManager requests = new RequestManager(now::get);
		UUID sender = UUID.randomUUID();
		UUID target = UUID.randomUUID();

		requests.add(sender, target, RequestManager.Type.TO_TARGET, 10, 3);
		assertThat(requests.find(target, sender)).isPresent();

		now.set(11_000L);
		assertThat(requests.find(target, sender)).isEmpty();
		assertThat(requests.latest(target)).isEmpty();
		assertThat(requests.inbox(target)).isEmpty();
	}

	@Test
	void removeLatestAndRemoveSpecificConsumeRequests() {
		RequestManager requests = new RequestManager(() -> 1_000L);
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		UUID target = UUID.randomUUID();

		requests.add(first, target, RequestManager.Type.TO_TARGET, 60, 5);
		requests.add(second, target, RequestManager.Type.HERE, 60, 5);
		RequestManager.Request latest = requests.removeLatest(target).orElseThrow();

		assertThat(latest.requester()).isEqualTo(second);
		assertThat(requests.find(target, second)).isEmpty();
		assertThat(requests.find(target, first)).isPresent();

		RequestManager.Request specific = requests.remove(target, first).orElseThrow();
		assertThat(specific.type()).isEqualTo(RequestManager.Type.TO_TARGET);
		assertThat(requests.inbox(target)).isEmpty();
	}

	@Test
	void removePlayerClearsIncomingAndOutgoingRequests() {
		RequestManager requests = new RequestManager(() -> 1_000L);
		UUID player = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		UUID third = UUID.randomUUID();

		requests.add(player, other, RequestManager.Type.TO_TARGET, 60, 5);
		requests.add(third, player, RequestManager.Type.HERE, 60, 5);
		requests.removePlayer(player);

		assertThat(requests.inbox(other)).isEmpty();
		assertThat(requests.inbox(player)).isEmpty();
		assertThat(requests.inbox(third)).isEmpty();
	}
}
