package io.github.william730papa.earlylogin.client;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.core.ConnectionLoginState;
import io.github.william730papa.earlylogin.core.EarlyLoginCoordinator;
import io.github.william730papa.earlylogin.core.PromptChannel;
import io.github.william730papa.earlylogin.core.ServerMatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.file.Path;
import java.util.Optional;

public final class EarlyLoginRuntime {

    public static final String MOD_ID = "earlylogin";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile ConfigStore configStore;
    private static final ConnectionLoginState LOGIN_STATE = new ConnectionLoginState();
    private static volatile EarlyLoginCoordinator coordinator;

    private static volatile String targetServerAddress = "";
    private static volatile String playerUsername = "";

    private EarlyLoginRuntime() {
    }

    public static synchronized void init(Path configDir) {
        if (configStore != null) {
            return;
        }
        ConfigStore store = new ConfigStore(configDir);
        store.init();
        configStore = store;
        coordinator = new EarlyLoginCoordinator(store, LOGIN_STATE);
        LOGGER.info("EarlyLogin initialized (config: {})", store.configFile());
    }

    public static ConfigStore store() {
        return configStore;
    }

    public static void onConnectScreenStart(String address) {
        LOGIN_STATE.reset();
        targetServerAddress = ServerMatcher.normalizeHost(address);
        captureUsernameSafe();
    }

    public static void onLoggingIn(String serverAddress, String username) {
        if (serverAddress != null && !serverAddress.isBlank()) {
            targetServerAddress = ServerMatcher.normalizeHost(serverAddress);
        }
        if (username != null && !username.isBlank()) {
            playerUsername = username;
        }
        LOGIN_STATE.markPlayStarted();
    }

    public static void onDisconnect() {
        LOGIN_STATE.reset();
    }

    /**
     * Runs on the Netty IO thread BEFORE PacketUtils queues handling onto the Render thread.
     * Never throws; never logs plaintext passwords or resolved commands.
     */
    public static void onInboundPacket(Connection connection, Packet<?> packet) {
        try {
            ConfigStore store = configStore;
            EarlyLoginCoordinator coord = coordinator;
            if (store == null || coord == null || connection == null || packet == null) {
                return;
            }
            if (connection.isMemoryConnection()) {
                return;
            }
            if (packet instanceof ClientboundStartConfigurationPacket || packet instanceof ClientboundLoginPacket) {
                LOGIN_STATE.resetForServerSwitch(store.get().rearmOnServerSwitch());
                if (packet instanceof ClientboundLoginPacket) {
                    LOGIN_STATE.markPlayStarted();
                }
                return;
            }
            if (!(connection.getPacketListener() instanceof ClientPacketListener)) {
                return;
            }

            PromptChannel channel;
            Component content;
            if (packet instanceof ClientboundSystemChatPacket sysChat) {
                channel = sysChat.overlay() ? PromptChannel.ACTION_BAR : PromptChannel.SYSTEM_CHAT;
                content = sysChat.content();
            } else if (packet instanceof ClientboundSetActionBarTextPacket actionBar) {
                channel = PromptChannel.ACTION_BAR;
                content = actionBar.text();
            } else if (packet instanceof ClientboundSetTitleTextPacket title) {
                channel = PromptChannel.TITLE;
                content = title.text();
            } else if (packet instanceof ClientboundSetSubtitleTextPacket subtitle) {
                channel = PromptChannel.SUBTITLE;
                content = subtitle.text();
            } else {
                // Explicitly ignore ClientboundPlayerChatPacket and all other packets.
                return;
            }

            if (content == null) {
                return;
            }
            LOGIN_STATE.markPlayStarted();

            String host = resolveHost(connection);
            String username = resolveUsername();
            Optional<EarlyLoginCoordinator.DispatchDecision> decision =
                coord.evaluate(channel, content.getString(), host, username);

            if (decision.isPresent()) {
                EarlyLoginCoordinator.DispatchDecision d = decision.get();
                connection.send(new ServerboundChatCommandPacket(d.command()));
                if (d.logSafeStatus()) {
                    LOGGER.info(d.safeLogSummary());
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("EarlyLogin suppressed unexpected error on inbound packet: {}", t.getClass().getSimpleName());
        }
    }

    private static String resolveHost(Connection connection) {
        String captured = targetServerAddress;
        if (captured != null && !captured.isEmpty()) {
            return captured;
        }
        SocketAddress remote = connection.getRemoteAddress();
        if (remote instanceof InetSocketAddress inet) {
            String host = inet.getHostString();
            if (host != null && !host.isBlank()) {
                return ServerMatcher.normalizeHost(host + ":" + inet.getPort());
            }
        }
        return "";
    }

    private static String resolveUsername() {
        String cached = playerUsername;
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        captureUsernameSafe();
        return playerUsername;
    }

    private static void captureUsernameSafe() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getUser() != null) {
                String name = mc.getUser().getName();
                if (name != null && !name.isBlank()) {
                    playerUsername = name;
                }
            }
        } catch (Throwable ignored) {
            // Keep existing cached username safely.
        }
    }
}
