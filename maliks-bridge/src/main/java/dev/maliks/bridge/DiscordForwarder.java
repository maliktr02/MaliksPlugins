package dev.maliks.bridge;

/**
 * Sink for Discord-bound text. The DiscordSRV-backed implementation is only
 * ever constructed while DiscordSRV is installed and enabled, so nothing else
 * has to know the API classes exist.
 */
public interface DiscordForwarder {

	/** True when messages can currently reach Discord. */
	boolean available();

	/** Display name of the target channel. */
	String channelName();

	/** Sends one plain-text/markdown line; failures are logged, never thrown. */
	void send(String text);
}
