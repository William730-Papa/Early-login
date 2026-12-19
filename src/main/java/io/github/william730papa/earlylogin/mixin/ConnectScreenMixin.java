package io.github.william730papa.earlylogin.mixin;

import io.github.william730papa.earlylogin.client.EarlyLoginRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ConnectScreen.class, remap = false)
public abstract class ConnectScreenMixin {

    @Inject(
        method = "startConnecting",
        at = @At("HEAD"),
        remap = false
    )
    private static void earlylogin$onStartConnecting(
        Screen parent,
        Minecraft minecraft,
        ServerAddress address,
        ServerData serverData,
        boolean isQuickPlay,
        TransferState transferState,
        CallbackInfo ci
    ) {
        String captured = "";
        if (serverData != null && serverData.ip != null && !serverData.ip.isBlank()) {
            captured = serverData.ip;
        } else if (address != null && address.getHost() != null) {
            captured = address.getHost() + ":" + address.getPort();
        }
        EarlyLoginRuntime.onConnectScreenStart(captured);
    }
}
