package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.TumbleRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a little controlled secondary motion to a floating player model so it
 * reads as a person holding their posture in microgravity instead of a rigid
 * mannequin pinned sideways.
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
        float roll = (float) Math.toRadians(tumble.gravityphysicslib$tumbleRoll());
        float pitch = (float) Math.toRadians(tumble.gravityphysicslib$tumblePitch());
        float phase = state.ageInTicks * 0.085F;
        float splay = 0.045F + 0.025F * (float) Math.sin(phase * 0.7F)
                + Math.abs(roll) * 0.16F;
        float drift = phase * 0.65F;
        model.rightArm.zRot -= splay;
        model.leftArm.zRot += splay;
        model.rightLeg.zRot -= splay * 0.35F;
        model.leftLeg.zRot += splay * 0.35F;
        model.rightArm.xRot += 0.07F * (float) Math.sin(drift);
        model.leftArm.xRot -= 0.07F * (float) Math.sin(drift + 1.3F);
        model.rightLeg.xRot += 0.035F * (float) Math.sin(drift + 0.6F);
        model.leftLeg.xRot -= 0.035F * (float) Math.sin(drift + 1.9F);
        model.head.zRot -= roll * 0.35F;
        model.head.xRot -= pitch * 0.15F;
    }
}
