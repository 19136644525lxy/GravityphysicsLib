package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /**
     * The accepted teleport position has just been snapped onto the player.
     * Reset the transit tracker before vanilla moves the player's chunk
     * tickets for this packet, otherwise the teleport distance would look
     * like high-speed travel.
     */
    @Inject(
            method = "handleAcceptTeleportPacket",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;handlePlayerPositionChange(DDDFFZZ)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void gravityphysicslib$resetTransitOnTeleport(ServerboundAcceptTeleportationPacket packet,
                                                          CallbackInfo cir) {
        GravityManager.INSTANCE.onTeleportAccepted(this.player);
    }
}
