package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.ClientElytraRoll;
import github.yifei.gravityphysicslib.client.ClientPlayerAttitude;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the first-person camera share the local player's full-body quaternion
 * for zero-gravity tumbling and opt-in elytra banking. The mouse rotates the body, so
 * pitch, yaw and roll arrive together without a gimbal lock or artificial
 * banking spring. Players who prefer a horizon-locked view can disable this
 * with the camera-follow-attitude option. Detached third-person cameras are
 * never overwritten: their orientation is mirrored by vanilla and must stay
 * independent of the first-person body attitude, especially in the F5 front view.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$applyZeroGravityAttitude(
            CameraRenderState state, DeltaTracker deltaTracker, CallbackInfo callbackInfo) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Camera camera = (Camera) (Object) this;
        if (player == null || camera.entity() != player
                || !state.isFirstPerson) {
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
        state.orientation.set(attitude.x(), attitude.y(), attitude.z(), attitude.w());
        ZeroGravityOrientation.LookAngles look = ZeroGravityOrientation.lookAngles(attitude);
        state.xRot = look.pitchDegrees();
        state.yRot = look.yawDegrees();
        if (state.viewRotationMatrix != null) {
            state.viewRotationMatrix.rotation(state.orientation.conjugate(new Quaternionf()));
        }
    }
}
