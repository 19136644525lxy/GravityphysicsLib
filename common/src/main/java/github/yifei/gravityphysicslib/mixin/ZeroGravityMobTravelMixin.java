package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Some mobs override travel without delegating to LivingEntity.travel. Cancel
 * their vanilla travel in zero gravity as well; the authoritative movement is
 * then performed once at the end of aiStep by GravityManager.
 */
@Mixin(targets = {
        "net.minecraft.world.entity.monster.Ghast",
        "net.minecraft.world.entity.animal.allay.Allay",
        "net.minecraft.world.entity.animal.happyghast.HappyGhast",
        "net.minecraft.world.entity.monster.Phantom",
        "net.minecraft.world.entity.animal.camel.Camel",
        "net.minecraft.world.entity.animal.squid.Squid"
})
public abstract class ZeroGravityMobTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void gravityphysicslib$suppressZeroGravityTravel(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof Mob mob
                && GravityManager.INSTANCE.shouldSuppressZeroGravityMobTravel(mob)) {
            ci.cancel();
        }
    }
}
