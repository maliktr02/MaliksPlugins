package dev.maliks.core;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksEvents;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler;
import dev.maliks.api.MaliksServices;
import dev.maliks.api.MaliksStorage;

/** {@link MaliksAPI} implementation exposing every service from one place. */
public record CoreApi(String version, MaliksServices services, MaliksEvents events, MaliksScheduler scheduler,
		MaliksMessages messages, MaliksStorage storage) implements MaliksAPI {
}
