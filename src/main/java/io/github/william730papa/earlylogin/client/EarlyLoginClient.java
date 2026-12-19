package io.github.william730papa.earlylogin.client;

import com.mojang.brigadier.Command;
import io.github.william730papa.earlylogin.client.gui.EarlyLoginConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = EarlyLoginRuntime.MOD_ID, dist = Dist.CLIENT)
public final class EarlyLoginClient {

    public EarlyLoginClient(IEventBus modBus, ModContainer container) {
        EarlyLoginRuntime.init(FMLPaths.CONFIGDIR.get());

        container.registerExtensionPoint(
            IConfigScreenFactory.class,
            (modContainer, parent) -> new EarlyLoginConfigScreen(parent, EarlyLoginRuntime.store())
        );

        NeoForge.EVENT_BUS.addListener(this::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
    }

    private void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = mc.getCurrentServer();
        String serverIp = data != null ? data.ip : "";
        String username = mc.getUser() != null ? mc.getUser().getName() : "";
        EarlyLoginRuntime.onLoggingIn(serverIp, username);
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        EarlyLoginRuntime.onDisconnect();
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("earlylogin")
                .then(Commands.literal("reload").executes(ctx -> {
                    EarlyLoginRuntime.store().reload();
                    ctx.getSource().sendSuccess(
                        () -> Component.translatable("earlylogin.command.reloaded"),
                        false
                    );
                    return Command.SINGLE_SUCCESS;
                }))
        );
    }
}
