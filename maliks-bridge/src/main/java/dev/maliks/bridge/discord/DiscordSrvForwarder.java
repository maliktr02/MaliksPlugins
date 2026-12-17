package dev.maliks.bridge.discord;

import dev.maliks.bridge.DiscordForwarder;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Forwarder backed by DiscordSRV's public API and its bundled (relocated) JDA.
 *
 * <p>
 * This is the only class in the suite that touches DiscordSRV types; it is
 * constructed reflectively-free but strictly behind an installed-plugin check,
 * so servers without DiscordSRV never link it.
 */
public final class DiscordSrvForwarder implements DiscordForwarder {

	private final String channelName;
	private final Logger logger;

	public DiscordSrvForwarder(String channelName, Logger logger) {
		this.channelName = channelName;
		this.logger = logger;
	}

	@Override
	public boolean available() {
		if (!DiscordSRV.isReady) {
			return false;
		}
		TextChannel channel = channel();
		return channel != null && channel.canTalk();
	}

	@Override
	public String channelName() {
		return channelName == null ? "main" : channelName;
	}

	@Override
	public void send(String text) {
		TextChannel channel = channel();
		if (channel == null || !channel.canTalk()) {
			return;
		}
		try {
			channel.sendMessage(text).queue(ignored -> {
			}, error -> logger.log(Level.WARNING, "Discord message could not be delivered", error));
		} catch (RuntimeException exception) {
			logger.log(Level.WARNING, "Discord message could not be queued", exception);
		}
	}

	private TextChannel channel() {
		DiscordSRV discord = DiscordSRV.getPlugin();
		if (discord == null) {
			return null;
		}
		return channelName == null ? discord.getMainTextChannel() : discord.getOptionalTextChannel(channelName);
	}
}
