package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.ClientPlayerAttitude;
import github.yifei.gravityphysicslib.client.ClientElytraRoll;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Advances and streams the local player's full-body zero-gravity attitude. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "tick()V", at = @At("TAIL"))
    private void gravityphysicslib$tickAttitude(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        ClientPlayerAttitude.INSTANCE.tick(player);
        ClientElytraRoll.INSTANCE.tick(player);
    }
}
