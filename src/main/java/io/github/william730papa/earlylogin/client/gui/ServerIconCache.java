package io.github.william730papa.earlylogin.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.william730papa.earlylogin.client.EarlyLoginRuntime;
import io.github.william730papa.earlylogin.core.ServerMatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads multiplayer server entries (current server, last direct-connect IP, and saved servers.dat)
 * and caches their icons as reusable DynamicTextures with clean vanilla fallback.
 */
public final class ServerIconCache {

    public static final ResourceLocation UNKNOWN_ICON =
        ResourceLocation.withDefaultNamespace("textures/misc/unknown_server.png");

    private static final Map<String, ResourceLocation> ICON_CACHE = new HashMap<>();

    private ServerIconCache() {
    }

    public enum Source {
        CURRENT,
        LAST_DIRECT,
        SAVED
    }

    public record ServerEntry(String name, String address, Source source, ResourceLocation icon) {
    }

    public static List<ServerEntry> loadAvailableServers(Minecraft mc) {
        List<ServerEntry> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (mc == null) {
            return result;
        }

        // 1. Currently connected server
        try {
            ServerData current = mc.getCurrentServer();
            if (current != null && current.ip != null && !current.ip.isBlank()) {
                String norm = ServerMatcher.normalizeHost(current.ip);
                if (!norm.isEmpty() && seen.add(norm)) {
                    String name = (current.name == null || current.name.isBlank()) ? current.ip : current.name;
                    result.add(new ServerEntry(name, current.ip.trim(), Source.CURRENT, iconFor(mc, norm, current.getIconBytes())));
                }
            }
        } catch (Throwable ignored) {
            // Keep UI resilient even if launcher/mod alters ServerData state.
        }

        // 2. Saved multiplayer servers from servers.dat
        try {
            ServerList list = new ServerList(mc);
            list.load();
            for (int i = 0; i < list.size(); i++) {
                ServerData data = list.get(i);
                if (data == null || data.ip == null || data.ip.isBlank()) {
                    continue;
                }
                String norm = ServerMatcher.normalizeHost(data.ip);
                if (!norm.isEmpty() && seen.add(norm)) {
                    String name = (data.name == null || data.name.isBlank()) ? data.ip : data.name;
                    result.add(new ServerEntry(name, data.ip.trim(), Source.SAVED, iconFor(mc, norm, data.getIconBytes())));
                }
            }
        } catch (Throwable ignored) {
            // Keep UI resilient if servers.dat is missing or unreadable.
        }

        // 3. Last Direct Connect IP (options.lastMpIp)
        try {
            String lastIp = mc.options != null ? mc.options.lastMpIp : null;
            if (lastIp != null && !lastIp.isBlank()) {
                String norm = ServerMatcher.normalizeHost(lastIp);
                if (!norm.isEmpty() && seen.add(norm)) {
                    result.add(new ServerEntry(lastIp.trim(), lastIp.trim(), Source.LAST_DIRECT, UNKNOWN_ICON));
                }
            }
        } catch (Throwable ignored) {
            // Ignore unreadable options.
        }

        return result;
    }

    public static ServerEntry findByAddress(Minecraft mc, String rawAddress) {
        String norm = ServerMatcher.normalizeHost(rawAddress);
        if (norm.isEmpty()) {
            return null;
        }
        for (ServerEntry entry : loadAvailableServers(mc)) {
            if (ServerMatcher.normalizeHost(entry.address()).equals(norm)) {
                return entry;
            }
        }
        return null;
    }

    private static ResourceLocation iconFor(Minecraft mc, String normAddress, byte[] iconBytes) {
        if (iconBytes == null || iconBytes.length == 0) {
            return ICON_CACHE.getOrDefault(normAddress, UNKNOWN_ICON);
        }
        String cacheKey = normAddress + "#" + iconBytes.length + "#" + java.util.Arrays.hashCode(iconBytes);
        ResourceLocation cached = ICON_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        try {
            NativeImage image = NativeImage.read(iconBytes);
            DynamicTexture texture = new DynamicTexture(image);
            String safeId = "server_icon/" + Integer.toUnsignedString(cacheKey.hashCode(), 16);
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(EarlyLoginRuntime.MOD_ID, safeId);
            mc.getTextureManager().register(loc, texture);
            ICON_CACHE.put(cacheKey, loc);
            ICON_CACHE.put(normAddress, loc);
            return loc;
        } catch (Throwable ignored) {
            return UNKNOWN_ICON;
        }
    }
}
