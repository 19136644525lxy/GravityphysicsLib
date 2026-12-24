package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional, input-controlled camera banking in zero gravity. Mouse yaw and
 * pitch always stay under the player's control; enabling this option only
 * adds a small, smoothed roll toward the current strafe input.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Unique
    private static final float gravityphysicslib$CAMERA_BANK_DEGREES = 12.0F;

    @Unique
    private float gravityphysicslib$cameraRoll;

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
            this.gravityphysicslib$cameraRoll = 0.0F;
            return;
        }
        if (!player.isAlive() || player.isNoGravity() || player.isSpectator()
                || player.isPassenger() || player.isSleeping() || player.isFallFlying()
                || player.getAbilities().flying || player.isInWater() || player.isInLava()
                || !GravityManager.INSTANCE.isZeroGravity(player)) {
            this.gravityphysicslib$cameraRoll = 0.0F;
            return;
        }
        double strafe = 0.0;
        if (player.input != null && player.input.keyPresses != null) {
            strafe = (player.input.keyPresses.left() ? 1.0 : 0.0)
                    - (player.input.keyPresses.right() ? 1.0 : 0.0);
        }
        float target = (float) strafe * gravityphysicslib$CAMERA_BANK_DEGREES;
        float deltaTicks = Math.max(0.0F,
                Math.min(0.5F, deltaTracker.getRealtimeDeltaTicks()));
        float alpha = (float) (1.0 - Math.exp(-deltaTicks * 0.35));
        this.gravityphysicslib$cameraRoll +=
                (target - this.gravityphysicslib$cameraRoll) * alpha;
        if (Math.abs(this.gravityphysicslib$cameraRoll) < 0.01F) {
            this.gravityphysicslib$cameraRoll = 0.0F;
        }
        float roll = this.gravityphysicslib$cameraRoll;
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
