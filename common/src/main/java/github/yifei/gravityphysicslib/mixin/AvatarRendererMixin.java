package github.yifei.gravityphysicslib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import github.yifei.gravityphysicslib.client.TumbleRenderState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Elytra free-flight replaces vanilla's fixed swim-pose rotation with the
 * pilot's full-body attitude. The base living renderer has already installed
 * that attitude; vanilla's additional prone pitch and banking yaw would rotate
 * it a second time. Ordinary gliders and vanilla zero-g pilots keep both calls.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Redirect(
            method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V")
    )
    private void gravityphysicslib$skipProneRotation(PoseStack poseStack, Axis axis, float degrees,
                                                     AvatarRenderState state, PoseStack ignoredStack,
                                                     float bodyRot, float entityScale) {
        if (!gravityphysicslib$ownsAttitude(state)) {
            poseStack.rotateDegrees(axis, degrees);
        }
    }

    @Redirect(
            method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V")
    )
    private void gravityphysicslib$skipFlyingBank(PoseStack poseStack, Axis axis, float radians,
                                                  AvatarRenderState state, PoseStack ignoredStack,
                                                  float bodyRot, float entityScale) {
        if (!gravityphysicslib$ownsAttitude(state)) {
            poseStack.rotate(axis, radians);
        }
    }

    private static boolean gravityphysicslib$ownsAttitude(AvatarRenderState state) {
        return state instanceof TumbleRenderState tumble
                && state.isFallFlying && !state.isAutoSpinAttack
                && tumble.gravityphysicslib$isTumbling()
                && tumble.gravityphysicslib$isFullBodyPose();
    }
}
