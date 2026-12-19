package io.github.william730papa.earlylogin.mixin;

import io.github.william730papa.earlylogin.client.EarlyLoginRuntime;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Connection.class, remap = false)
public abstract class ConnectionMixin {

    @Inject(
        method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void earlylogin$onChannelRead0(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        EarlyLoginRuntime.onInboundPacket((Connection) (Object) this, packet);
    }

    @Inject(
        method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void earlylogin$onDisconnect(DisconnectionDetails details, CallbackInfo ci) {
        EarlyLoginRuntime.onDisconnect();
    }
}
