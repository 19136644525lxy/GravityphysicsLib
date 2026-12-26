package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.ClientPlayerAttitude;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Installs the client-side mouse-look handler once the game is constructed. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void gravityphysicslib$registerLookHandler(CallbackInfo ci) {
        ClientPlayerAttitude.INSTANCE.setHandler();
    }
}
