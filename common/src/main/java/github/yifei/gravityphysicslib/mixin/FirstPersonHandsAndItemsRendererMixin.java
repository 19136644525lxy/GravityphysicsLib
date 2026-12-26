package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.ClientElytraRoll;
import github.yifei.gravityphysicslib.client.ClientPlayerAttitude;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The camera already carries the complete body attitude in these modes. Adding
 * vanilla's separate view-pitch/view-yaw offsets to the hands on top of that
 * makes the arms counter-rotate and swing across the screen during a turn.
 * Keep vanilla item use and swing animations, but drop only that extra view
 * offset while the attitude camera is active.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {
    @Inject(
            method = "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
                    + "Lnet/minecraft/client/renderer/state/level/PlayerRenderState;"
                    + "Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V",
            at = @At("HEAD")
    )
    private void gravityphysicslib$removeDoubleViewOffset(
            float partialTicks, PoseStack poseStack, SubmitNodeCollector collector,
            PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
            CallbackInfo callbackInfo) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        ZeroGravityOrientation.Pose attitude = null;
        if (GravityConfig.get().zeroGravityCameraRoll()) {
            attitude = ClientPlayerAttitude.INSTANCE.currentPose(player);
        }
        if (attitude == null) {
            attitude = ClientElytraRoll.INSTANCE.currentPose(player);
        }
        if (attitude == null) {
            return;
        }
        state.viewXRot = state.xBob;
        state.viewYRot = state.yBob;
    }
}
