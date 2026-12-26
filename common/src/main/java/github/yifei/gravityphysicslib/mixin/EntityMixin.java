package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow
    private float xRot;

    @Inject(method = "getGravity", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$customGravity(CallbackInfoReturnable<Double> cir) {
        Entity self = (Entity) (Object) this;
        Double custom = GravityManager.INSTANCE.customGravity(self);
        if (custom != null) {
            cir.setReturnValue(custom);
        }
    }

    @Inject(method = "getAirDrag", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$noAirDrag(CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;
        if (GravityManager.INSTANCE.useNoAirDrag(self)) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void gravityphysicslib$zeroGravityLift(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        GravityManager.INSTANCE.applyZeroGravityLift(self);
    }

    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 gravityphysicslib$terminalVelocity(Vec3 delta) {
        Entity self = (Entity) (Object) this;
        return GravityManager.INSTANCE.clampTerminalVelocity(self, delta);
    }

    /**
     * Vanilla clamps vertical view rotation to [-90, 90]. Zero-gravity players
     * need full pitch freedom for 3D movement and model orientation, and
     * elytra gliding unlocks vertical look in every gravity, so bypass the
     * clamp while the player is eligible. All other entities keep vanilla
     * behavior.
     */
    @Inject(method = "setXRot(F)V", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$unclampedXRot(float value, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self instanceof Player player
                && GravityManager.INSTANCE.canUseFreeLook(player)) {
            if (Float.isFinite(value)) {
                this.xRot = value;
            }
            ci.cancel();
        }
    }

    /**
     * Mouse look goes through Entity.turn. For eligible zero-gravity players
     * this first delegates to the full-body quaternion controller; eligible
     * elytra gliders and the legacy fallback bypass both clamp calls and keep
     * xRot/xRotO continuous so interpolation and the model follow rotations
     * past 90 degrees without snapping.
     */
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$unclampedTurn(double yawInput, double pitchInput, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof Player player)) {
            return;
        }
        float pitchDelta = (float) pitchInput * 0.15F;
        float yawDelta = (float) yawInput * 0.15F;
        // Full-body attitude steering must also work when the legacy
        // unlimited-look switch is off: the quaternion has no pitch limit.
        if (GravityManager.INSTANCE.handleClientPlayerTurn(player, yawDelta, pitchDelta)) {
            // The client attitude controller already rotated the whole body
            // quaternion and published its forward direction to the entity.
            if (self.getVehicle() != null) {
                self.getVehicle().onPassengerTurned(self);
            }
            ci.cancel();
            return;
        }
        if (!GravityManager.INSTANCE.canUseFreeLook(player)) {
            return;
        }
        if (Float.isFinite(pitchDelta)) {
            this.xRot += pitchDelta;
            self.xRotO += pitchDelta;
        }
        if (Float.isFinite(yawDelta)) {
            self.setYRot(self.getYRot() + yawDelta);
            self.yRotO += yawDelta;
        }
        if (self.getVehicle() != null) {
            self.getVehicle().onPassengerTurned(self);
        }
        ci.cancel();
    }

    /**
     * Teleports, server rotation sync and spawn packets use
     * absSnapRotationTo, which clamps pitch again. Packet rotations arrive
     * wrapped to [-180, 180); unwrap relative to the current value so a
     * continuous 360-degree pitch stays continuous on both sides.
     */
    @Inject(method = "absSnapRotationTo(FF)V", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$unclampedSnapRotation(float yaw, float pitch, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof Player player)
                || !GravityManager.INSTANCE.canUseFreeLook(player)) {
            return;
        }
        if (Float.isFinite(pitch)) {
            float current = Float.isFinite(this.xRot) ? this.xRot : 0.0F;
            this.xRot = current + Mth.wrapDegrees(pitch - current);
        }
        self.setYRot(yaw % 360.0F);
        self.xRotO = self.getXRot();
        self.yRotO = self.getYRot();
        ci.cancel();
    }
}
