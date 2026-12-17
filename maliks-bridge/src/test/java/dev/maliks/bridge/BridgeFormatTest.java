package dev.maliks.bridge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BridgeFormatTest {

	@Test
	void applyReplacesKnownKeysAndKeepsUnknownOnes() {
		String result = BridgeFormat.apply("{actor} banned {target} [{duration}]",
				Map.of("actor", "Op", "target", "Griefer", "duration", "permanent"));

		assertThat(result).isEqualTo("Op banned Griefer [permanent]");
		assertThat(BridgeFormat.apply("{unknown} stays", Map.of())).isEqualTo("{unknown} stays");
	}

	@Test
	void applySkipsNullValues() {
		Map<String, String> values = new java.util.HashMap<>();
		values.put("actor", null);
		values.put("target", "Griefer");

		assertThat(BridgeFormat.apply("{actor} -> {target}", values)).isEqualTo("{actor} -> Griefer");
	}

	@Test
	void verbsArePastTense() {
		assertThat(BridgeFormat.verb("BAN")).isEqualTo("banned");
		assertThat(BridgeFormat.verb("mute")).isEqualTo("muted");
		assertThat(BridgeFormat.verb("WARN")).isEqualTo("warned");
		assertThat(BridgeFormat.verb("KICK")).isEqualTo("kicked");
		assertThat(BridgeFormat.verb("jail")).isEqualTo("jail");
		assertThat(BridgeFormat.verb(null)).isEqualTo("punished");
	}

	@Test
	void durationCoversPermanentExpiryAndComponents() {
		long now = 1_000_000_000L;

		assertThat(BridgeFormat.duration(null, now)).isEqualTo("permanent");
		assertThat(BridgeFormat.duration(now - 1, now)).isEqualTo("expiring");
		assertThat(BridgeFormat.duration(now, now)).isEqualTo("expiring");
		assertThat(BridgeFormat.duration(now + 30_000, now)).isEqualTo("0m");
		assertThat(BridgeFormat.duration(now + 45 * 60_000L, now)).isEqualTo("45m");
		assertThat(BridgeFormat.duration(now + 2 * 3_600_000L, now)).isEqualTo("2h");
		assertThat(BridgeFormat.duration(now + 26 * 3_600_000L + 5 * 60_000L, now)).isEqualTo("1d 2h 5m");
		assertThat(BridgeFormat.duration(now + 7 * 86_400_000L, now)).isEqualTo("7d");
	}
}
