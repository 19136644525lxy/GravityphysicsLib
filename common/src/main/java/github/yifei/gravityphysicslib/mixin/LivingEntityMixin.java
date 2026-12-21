package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "calculateFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double gravityphysicslib$calibratedFallDistance(double fallDistance) {
        LivingEntity self = (LivingEntity) (Object) this;
        return GravityManager.INSTANCE.adjustFallDistance(self, fallDistance);
    }
}
