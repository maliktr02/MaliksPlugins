package dev.maliks.bridge;

/** Sink used while no usable DiscordSRV exists; drops every message. */
public final class NoopForwarder implements DiscordForwarder {

	@Override
	public boolean available() {
		return false;
	}

	@Override
	public String channelName() {
		return "none";
	}

	@Override
	public void send(String text) {
		// Nothing to forward to.
	}
}
