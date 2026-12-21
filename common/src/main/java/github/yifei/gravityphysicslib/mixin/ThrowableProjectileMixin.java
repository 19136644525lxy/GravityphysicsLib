package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ThrowableProjectile.class)
public abstract class ThrowableProjectileMixin {
    @Inject(method = "getAirDrag", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$noAirDrag(CallbackInfoReturnable<Float> cir) {
        if (GravityManager.INSTANCE.useNoAirDrag((Entity) (Object) this)) {
            cir.setReturnValue(1.0F);
        }
    }
}
