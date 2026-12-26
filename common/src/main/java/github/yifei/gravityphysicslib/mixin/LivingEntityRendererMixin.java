package github.yifei.gravityphysicslib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import github.yifei.gravityphysicslib.client.ClientElytraRoll;
import github.yifei.gravityphysicslib.client.ClientPlayerAttitude;
import github.yifei.gravityphysicslib.client.TumbleRenderState;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.ElytraFlightOrientation;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import github.yifei.gravityphysicslib.internal.ZeroGravityTumble;
import net.minecraft.client.Minecraft;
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

/** Client-only visual tumbling for living mobs and full-body attitude for players. */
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
        boolean zeroGravityActive = GravityConfig.get().zeroGravityTumbling()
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
        ZeroGravityOrientation.Pose elytraPose = null;
        if (entity instanceof Player && entity.isAlive() && entity.deathTime == 0
                && state.deathTime <= 0.0F && entity.isFallFlying()
                && !entity.isPassenger() && !entity.isSpectator() && !entity.isAutoSpinAttack()) {
            // Local pilots render their immediate attitude. Remote pilots use
            // the streamed pose even if this viewer has not enabled banking
            // for themselves; the server already authorized that stream.
            elytraPose = ClientElytraRoll.INSTANCE.currentPose(entity);
            if (elytraPose == null && entity != Minecraft.getInstance().player) {
                elytraPose = GravityManager.INSTANCE.clientOrientation(entity);
            }
        }
        boolean active = zeroGravityActive || elytraPose != null;
        tumble.gravityphysicslib$setTumbling(active);
        tumble.gravityphysicslib$setFullBodyPose(false);
        if (!active) {
            return;
        }
        tumble.gravityphysicslib$clearTumbleQuaternion();
        if (entity instanceof Player) {
            if (!zeroGravityActive) {
                if (elytraPose != null) {
                    // The attitude controller uses an upright flight frame.
                    // Compose the model's prone glide basis locally so the
                    // rendered pilot banks like a wing, not like a standing
                    // avatar tipped sideways. Camera and network attitudes
                    // stay in the flight frame.
                    ZeroGravityOrientation.Pose modelPose =
                            ElytraFlightOrientation.toProneModelPose(elytraPose);
                    tumble.gravityphysicslib$setFullBodyPose(true);
                    tumble.gravityphysicslib$setTumbleQuaternion(
                            modelPose.x(), modelPose.y(), modelPose.z(), modelPose.w());
                    tumble.gravityphysicslib$setTumbleAngularVelocity(
                            elytraPose.wx(), elytraPose.wy(), elytraPose.wz());
                    ZeroGravityTumble.Angles angles = ZeroGravityOrientation.euler(elytraPose);
                    tumble.gravityphysicslib$setTumbleAngles(
                            angles.pitch(), angles.roll(), angles.yaw());
                }
                return;
            }
            // Prefer the local, immediately mouse-steered attitude; remote
            // players use the smoothed attitude received from the server.
            ZeroGravityOrientation.Pose orientation =
                    ClientPlayerAttitude.INSTANCE.currentPose(entity);
            if (orientation == null) {
                orientation = GravityManager.INSTANCE.clientOrientation(entity);
            }
            if (orientation == null && state.bodyRot == state.bodyRot && state.yRot == state.yRot) {
                // No attitude stream yet: reproduce the look-aligned neutral
                // body orientation from the interpolated render state.
                orientation = ZeroGravityOrientation.fromEuler(
                        -state.xRot, 180.0F - (state.bodyRot + state.yRot), 0.0F);
            }
            if (orientation != null) {
                tumble.gravityphysicslib$setFullBodyPose(true);
                tumble.gravityphysicslib$setTumbleQuaternion(
                        orientation.x(), orientation.y(), orientation.z(), orientation.w());
                tumble.gravityphysicslib$setTumbleAngularVelocity(
                        orientation.wx(), orientation.wy(), orientation.wz());
                ZeroGravityTumble.Angles angles = ZeroGravityOrientation.euler(orientation);
                tumble.gravityphysicslib$setTumbleAngles(
                        angles.pitch(), angles.roll(), angles.yaw());
            }
            return;
        }
        UUID uuid = entity.getUUID();
        ZeroGravityTumble.Angles angles = GravityManager.INSTANCE.clientPostureAngles(entity);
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
        if (!tumble.gravityphysicslib$isTumbling()
                || !tumble.gravityphysicslib$hasTumbleQuaternion()) {
            if (tumble.gravityphysicslib$isTumbling()) {
                float halfHeight = state.boundingBoxHeight * 0.5F;
                poseStack.translate(0.0F, halfHeight, 0.0F);
                poseStack.rotateDegrees(Axis.YP, tumble.gravityphysicslib$tumbleYaw());
                poseStack.rotateDegrees(Axis.XP, tumble.gravityphysicslib$tumblePitch());
                poseStack.rotateDegrees(Axis.ZP, tumble.gravityphysicslib$tumbleRoll());
                poseStack.translate(0.0F, -halfHeight, 0.0F);
            }
            return;
        }
        Quaternionf rotation;
        if (tumble.gravityphysicslib$isFullBodyPose()) {
            // Vanilla already applied Ry(180 - bodyRot). Cancel that base and
            // replace it with the complete world-space body quaternion.
            ZeroGravityOrientation.Pose world = new ZeroGravityOrientation.Pose(
                    tumble.gravityphysicslib$tumbleQuatX(),
                    tumble.gravityphysicslib$tumbleQuatY(),
                    tumble.gravityphysicslib$tumbleQuatZ(),
                    tumble.gravityphysicslib$tumbleQuatW(), 0.0F, 0.0F, 0.0F);
            ZeroGravityOrientation.Pose relative =
                    ZeroGravityOrientation.bodyRelative(world, bodyRot);
            rotation = new Quaternionf(relative.x(), relative.y(), relative.z(), relative.w());
        } else {
            rotation = new Quaternionf(
                    tumble.gravityphysicslib$tumbleQuatX(),
                    tumble.gravityphysicslib$tumbleQuatY(),
                    tumble.gravityphysicslib$tumbleQuatZ(),
                    tumble.gravityphysicslib$tumbleQuatW());
        }
        float halfHeight = state.boundingBoxHeight * 0.5F;
        poseStack.translate(0.0F, halfHeight, 0.0F);
        poseStack.rotate(rotation);
        poseStack.translate(0.0F, -halfHeight, 0.0F);
    }
}
