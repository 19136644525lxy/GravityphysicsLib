package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.TumbleRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds inertia-driven secondary motion to a floating player model. Limbs
 * trail behind the body's angular velocity and drift slightly with a slow
 * idle sway, so the model reads as a relaxed body in microgravity instead of
 * a rigid mannequin.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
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
        // The whole body already carries the view yaw/pitch quaternion, so
        // vanilla's additional head look rotation would apply it twice.
        model.head.xRot = 0.0F;
        model.head.yRot = 0.0F;
        float roll = (float) Math.toRadians(tumble.gravityphysicslib$tumbleRoll());
        float spinX = (float) Math.toRadians(tumble.gravityphysicslib$tumbleSpinX());
        float spinY = (float) Math.toRadians(tumble.gravityphysicslib$tumbleSpinY());
        float spinZ = (float) Math.toRadians(tumble.gravityphysicslib$tumbleSpinZ());
        float speed = Math.min(1.0F, (float) Math.sqrt(spinX * spinX + spinY * spinY
                + spinZ * spinZ));
        float phase = state.ageInTicks * 0.075F;
        float sway = (float) Math.sin(phase);
        float splay = 0.05F + speed * 0.24F + Math.abs(roll) * 0.05F + sway * 0.018F;
        model.rightArm.zRot -= splay;
        model.leftArm.zRot += splay;
        model.rightLeg.zRot -= splay * 0.42F;
        model.leftLeg.zRot += splay * 0.42F;
        float yawTrail = Math.max(-0.28F, Math.min(0.28F, spinY * 1.4F));
        model.rightArm.zRot += yawTrail;
        model.leftArm.zRot += yawTrail;
        model.rightLeg.zRot += yawTrail * 0.35F;
        model.leftLeg.zRot += yawTrail * 0.35F;
        float pitchTrail = Math.max(-0.30F, Math.min(0.30F, -spinX * 1.6F));
        model.rightArm.xRot += pitchTrail + sway * 0.035F;
        model.leftArm.xRot += pitchTrail - sway * 0.035F;
        model.rightLeg.xRot += pitchTrail * 0.55F + sway * 0.018F;
        model.leftLeg.xRot += pitchTrail * 0.55F - sway * 0.018F;
        model.head.zRot -= roll * 0.22F;
    }
}
