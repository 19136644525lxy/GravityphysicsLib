package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.TumbleRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Relaxed microgravity secondary motion. The whole body already carries the
 * complete attitude quaternion, so this layer only shapes the limbs: they
 * float slightly spread, breathe with slow out-of-phase drift, and trail
 * behind the body's real angular velocity (degrees per tick). Removing the
 * old radian-conversion mistake makes the inertia strong enough to read as
 * weightless motion while keeping every joint angle bounded.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Unique
    private static final float gravityphysicslib$FULL_SPIN_DEGREES_PER_TICK = 8.0F;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$applyZeroGravityLimbs(AvatarRenderState state, CallbackInfo ci) {
        if (!(state instanceof TumbleRenderState tumble)
                || !tumble.gravityphysicslib$isTumbling()) {
            return;
        }
        PlayerModel model = (PlayerModel) (Object) this;
        // The body quaternion already contains the exact view direction, so a
        // second vanilla head-look rotation would rotate the head twice.
        float roll = (float) Math.toRadians(tumble.gravityphysicslib$tumbleRoll());
        float spinX = tumble.gravityphysicslib$tumbleSpinX();
        float spinY = tumble.gravityphysicslib$tumbleSpinY();
        float spinZ = tumble.gravityphysicslib$tumbleSpinZ();
        float speed = Math.min(1.0F, (float) Math.sqrt(spinX * spinX + spinY * spinY
                + spinZ * spinZ) / gravityphysicslib$FULL_SPIN_DEGREES_PER_TICK);
        float yawRate = bound(spinY / gravityphysicslib$FULL_SPIN_DEGREES_PER_TICK);
        float pitchRate = bound(-spinX / gravityphysicslib$FULL_SPIN_DEGREES_PER_TICK);
        float rollRate = bound(-spinZ / gravityphysicslib$FULL_SPIN_DEGREES_PER_TICK);

        float phase = state.ageInTicks * 0.055F;
        float breath = (float) Math.sin(phase);
        float rollDrift = (float) Math.sin(phase * 1.37F + 0.9F);
        float counterDrift = (float) Math.sin(phase * 0.83F + 1.7F);

        // Relaxed floating posture: arms lifted away from the torso, legs a
        // little apart; faster tumbling stretches the silhouette further.
        float splay = 0.16F + speed * 0.24F + Math.abs((float) Math.sin(roll)) * 0.07F;
        float rightSway = breath * 0.035F + rollDrift * 0.025F;
        float leftSway = -breath * 0.035F + counterDrift * 0.025F;

        model.rightArm.zRot -= splay + rightSway + yawRate * 0.24F + rollRate * 0.16F;
        model.leftArm.zRot += splay - leftSway + yawRate * 0.24F - rollRate * 0.16F;
        model.rightLeg.zRot -= splay * 0.36F + yawRate * 0.10F + rollRate * 0.07F;
        model.leftLeg.zRot += splay * 0.36F + yawRate * 0.10F - rollRate * 0.07F;

        // Limbs lag behind pitch/yaw rotation instead of snapping with it.
        float armPitchTrail = pitchRate * 0.34F;
        float legPitchTrail = pitchRate * 0.20F;
        model.rightArm.xRot += armPitchTrail + breath * 0.055F + rollDrift * 0.03F + 0.04F;
        model.leftArm.xRot += armPitchTrail - breath * 0.055F + counterDrift * 0.03F + 0.04F;
        model.rightLeg.xRot += legPitchTrail + (float) Math.sin(phase * 0.71F + 0.6F) * 0.05F
                - 0.03F;
        model.leftLeg.xRot += legPitchTrail + (float) Math.sin(phase * 0.67F + 1.9F) * 0.05F
                - 0.03F;

        // A slight counter-lean keeps the head relaxed and softly stabilized
        // inside the otherwise fully rotating body.
        model.head.xRot = -pitchRate * 0.16F + breath * 0.025F;
        model.head.yRot = yawRate * 0.22F + rollDrift * 0.045F;
        model.head.zRot = -roll * 0.18F + rollRate * 0.12F + rollDrift * 0.035F;
    }

    private static float bound(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }
}
