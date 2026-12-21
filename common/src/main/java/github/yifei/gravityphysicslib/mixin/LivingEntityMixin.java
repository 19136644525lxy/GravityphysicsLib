package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "calculateFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double gravityphysicslib$calibratedFallDistance(double fallDistance) {
        LivingEntity self = (LivingEntity) (Object) this;
        return GravityManager.INSTANCE.adjustFallDistance(self, fallDistance);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$zeroGravityFlight(Vec3 input, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Mob mob) {
            if (GravityManager.INSTANCE.shouldSuppressZeroGravityMobTravel(mob)) {
                ci.cancel();
            }
        } else if (GravityManager.INSTANCE.applyZeroGravityFlight(self, input)) {
            ci.cancel();
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void gravityphysicslib$zeroGravityMobControl(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        GravityManager.INSTANCE.applyZeroGravityMobControl(self);
    }
}
