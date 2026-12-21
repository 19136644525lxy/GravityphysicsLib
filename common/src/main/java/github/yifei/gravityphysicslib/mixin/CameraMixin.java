package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.ZeroGravityTumble;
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

import java.util.UUID;

/** Adds a visual camera roll for the local player while floating in zero gravity. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$applyZeroGravityCameraRoll(
            CameraRenderState state, DeltaTracker deltaTracker, CallbackInfo callbackInfo) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Camera camera = (Camera) (Object) this;
        if (player == null || camera.entity() != player
                || !GravityConfig.get().zeroGravityCameraRoll()) {
            return;
        }
        if (!player.isAlive() || player.isNoGravity() || player.isSpectator()
                || player.isPassenger() || player.isSleeping() || player.isFallFlying()
                || player.getAbilities().flying || player.isInWater() || player.isInLava()
                || !GravityManager.INSTANCE.isZeroGravity(player)) {
            return;
        }
        float roll;
        ZeroGravityTumble.Angles posture = GravityManager.INSTANCE
                .clientPostureAngles(player, player.getXRot());
        if (posture != null) {
            // Use the same extrapolated, frame-smoothed posture roll the
            // third-person player model renders with, so the camera and model
            // stay locked together instead of rolling independently.
            roll = posture.roll();
        } else {
            UUID uuid = player.getUUID();
            float age = player.tickCount
                    + deltaTracker.getGameTimeDeltaPartialTick(true);
            roll = ZeroGravityTumble.cameraRoll(
                    uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), age);
        }
        if (!Float.isFinite(roll) || roll == 0.0F) {
            return;
        }
        // Camera.extractRenderState has already copied the vanilla orientation and view
        // matrix. Rotate the orientation around the local forward axis and rebuild the
        // view matrix from the inverse rotation, matching NeoForge's camera roll behavior
        // without relying on the NeoForge-only setRotation(yaw, pitch, roll) overload.
        state.orientation.rotateZ((float) Math.toRadians(-roll));
        if (state.viewRotationMatrix != null) {
            state.viewRotationMatrix.rotation(state.orientation.conjugate(new Quaternionf()));
        }
    }
}
