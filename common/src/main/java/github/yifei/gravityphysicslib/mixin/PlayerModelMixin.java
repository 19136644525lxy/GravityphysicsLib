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
 * complete attitude quaternion, so this layer only adds a gentle float and a
 * small trailing lag. Earlier values read angular rates in radians and pushed
 * the arms far outside a natural silhouette whenever the player turned.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Unique
    private static final float gravityphysicslib$RATE_REFERENCE = 3.0F;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$applyZeroGravityLimbs(AvatarRenderState state, CallbackInfo ci) {
        if (!(state instanceof TumbleRenderState tumble)
                || !tumble.gravityphysicslib$isTumbling()) {
            return;
        }
        // Opt-in elytra flight keeps the vanilla glide pose for the arms,
        // wings and body pose; only its whole-body attitude is replaced.
        if (state.isFallFlying) {
            return;
        }
        PlayerModel model = (PlayerModel) (Object) this;
        // The body quaternion already contains the exact view direction, so a
        // second vanilla head-look rotation would rotate the head twice.
        float roll = (float) Math.toRadians(tumble.gravityphysicslib$tumbleRoll());
        float spinX = tumble.gravityphysicslib$tumbleSpinX();
        float spinY = tumble.gravityphysicslib$tumbleSpinY();
        float spinZ = tumble.gravityphysicslib$tumbleSpinZ();
        float speed = bound((float) Math.sqrt(spinX * spinX + spinY * spinY + spinZ * spinZ)
                / gravityphysicslib$RATE_REFERENCE);
        float yawRate = bound(spinY / gravityphysicslib$RATE_REFERENCE);
        float pitchRate = bound(-spinX / gravityphysicslib$RATE_REFERENCE);
        float rollRate = bound(-spinZ / gravityphysicslib$RATE_REFERENCE);

        // Slow, unequal breathing phases keep the float from looking like a
        // synchronized oscillation.
        float phase = state.ageInTicks * 0.042F;
        float breath = (float) Math.sin(phase);
        float rightDrift = (float) Math.sin(phase * 0.71F + 0.8F);
        float leftDrift = (float) Math.sin(phase * 0.63F + 2.1F);
        float legDrift = (float) Math.sin(phase * 0.57F + 1.3F);

        // Only a small relaxed spread, with a soft extra lift as the turn rate
        // rises; the silhouette stays close to a normal standing player.
        float spread = 0.075F + speed * 0.018F + Math.abs((float) Math.sin(roll)) * 0.025F;
        model.rightArm.zRot -= spread + breath * 0.012F + rightDrift * 0.008F
                + yawRate * 0.032F + rollRate * 0.022F;
        model.leftArm.zRot += spread - breath * 0.010F + leftDrift * 0.008F
                + yawRate * 0.032F - rollRate * 0.022F;
        model.rightLeg.zRot -= spread * 0.28F + legDrift * 0.006F
                + yawRate * 0.012F + rollRate * 0.008F;
        model.leftLeg.zRot += spread * 0.26F - legDrift * 0.006F
                + yawRate * 0.012F - rollRate * 0.008F;

        // A short lag behind pitch changes, plus tiny opposite-phase drift.
        model.rightArm.xRot += pitchRate * 0.06F + breath * 0.016F + rightDrift * 0.008F + 0.015F;
        model.leftArm.xRot += pitchRate * 0.06F - breath * 0.014F + leftDrift * 0.008F + 0.015F;
        model.rightLeg.xRot += pitchRate * 0.032F + legDrift * 0.012F - 0.008F;
        model.leftLeg.xRot += pitchRate * 0.032F - legDrift * 0.012F - 0.008F;

        // The head stays softly stabilized inside the rotating body instead
        // of counter-rotating on top of the already view-aligned head.
        model.head.xRot = -pitchRate * 0.04F + breath * 0.010F;
        model.head.yRot = yawRate * 0.045F + leftDrift * 0.012F;
        model.head.zRot = -roll * 0.028F - rollRate * 0.022F + rightDrift * 0.010F;
    }

    private static float bound(float value) {
        return Float.isFinite(value) ? Math.max(-1.0F, Math.min(1.0F, value)) : 0.0F;
    }
}
