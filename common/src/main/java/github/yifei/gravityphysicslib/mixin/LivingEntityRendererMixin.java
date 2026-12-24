package github.yifei.gravityphysicslib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import github.yifei.gravityphysicslib.client.TumbleRenderState;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import github.yifei.gravityphysicslib.internal.ZeroGravityTumble;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.joml.Quaternionf;

import java.util.UUID;

/** Client-only visual tumbling for living mobs in zero gravity. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$extractTumble(LivingEntity entity, LivingEntityRenderState state,
                                                  float partialTicks, CallbackInfo ci) {
        TumbleRenderState tumble = (TumbleRenderState) state;
        boolean active = GravityConfig.get().zeroGravityTumbling()
                && entity.isAlive()
                && entity.deathTime == 0
                && state.deathTime <= 0.0F
                && !entity.isSleeping()
                && !entity.isFallFlying()
                && !entity.isPassenger()
                && !entity.isSpectator()
                && !entity.isAutoSpinAttack()
                && !state.hasPose(Pose.SLEEPING)
                && !(entity instanceof Player player && player.getAbilities().flying)
                && GravityManager.INSTANCE.isZeroGravity(entity);
        tumble.gravityphysicslib$setTumbling(active);
        if (!active) {
            return;
        }
        tumble.gravityphysicslib$clearTumbleQuaternion();
        UUID uuid = entity.getUUID();
        ZeroGravityTumble.Angles angles = null;
        if (entity instanceof Player) {
            ZeroGravityOrientation.Pose orientation = GravityManager.INSTANCE.clientOrientation(entity);
            if (orientation != null) {
                tumble.gravityphysicslib$setTumbleQuaternion(
                        orientation.x(), orientation.y(), orientation.z(), orientation.w());
                tumble.gravityphysicslib$setTumbleAngularVelocity(
                        orientation.wx(), orientation.wy(), orientation.wz());
                angles = ZeroGravityOrientation.euler(orientation);
            }
        }
        if (angles == null) {
            angles = GravityManager.INSTANCE.clientPostureAngles(
                    entity, entity instanceof Player ? state.xRot : 0.0F);
        }
        if (angles == null) {
            angles = ZeroGravityTumble.angles(
                    uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(),
                    state.ageInTicks);
        }
        tumble.gravityphysicslib$setTumbleAngles(angles.pitch(), angles.roll(), angles.yaw());
    }

    @Inject(
            method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("TAIL")
    )
    private void gravityphysicslib$applyTumble(LivingEntityRenderState state, PoseStack poseStack,
                                               float bodyRot, float entityScale, CallbackInfo ci) {
        TumbleRenderState tumble = (TumbleRenderState) state;
        if (!tumble.gravityphysicslib$isTumbling()) {
            return;
        }
        float halfHeight = state.boundingBoxHeight * 0.5F;
        poseStack.translate(0.0F, halfHeight, 0.0F);
        if (tumble.gravityphysicslib$hasTumbleQuaternion()) {
            poseStack.rotate(new Quaternionf(
                    tumble.gravityphysicslib$tumbleQuatX(),
                    tumble.gravityphysicslib$tumbleQuatY(),
                    tumble.gravityphysicslib$tumbleQuatZ(),
                    tumble.gravityphysicslib$tumbleQuatW()));
        } else {
            poseStack.rotateDegrees(Axis.YP, tumble.gravityphysicslib$tumbleYaw());
            poseStack.rotateDegrees(Axis.XP, tumble.gravityphysicslib$tumblePitch());
            poseStack.rotateDegrees(Axis.ZP, tumble.gravityphysicslib$tumbleRoll());
        }
        poseStack.translate(0.0F, -halfHeight, 0.0F);
    }
}
