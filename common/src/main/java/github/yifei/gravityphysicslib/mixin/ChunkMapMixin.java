package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
    /**
     * Keep the entity-tracking loop at the start of ChunkMap.move running, so
     * newly spawned entities (in particular firework rockets) become visible
     * as soon as the local anchor chunk is ready, but skip moving the normal
     * view-distance player tickets while transiting.
     */
    @Inject(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;getLastSectionPos()Lnet/minecraft/core/SectionPos;"
            ),
            cancellable = true
    )
    private void gravityphysicslib$skipChunkMove(ServerPlayer player, CallbackInfo cir) {
        if (GravityManager.INSTANCE.shouldSkipChunkMove(player)) {
            cir.cancel();
        }
    }
}
