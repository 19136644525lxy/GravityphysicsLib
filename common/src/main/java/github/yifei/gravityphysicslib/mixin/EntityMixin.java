package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityMixin {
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
}
