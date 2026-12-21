package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.ZeroGravityTumble;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.UUID;

/** Adds a visual camera roll for the local player while floating in zero gravity. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyVariable(
            method = "setRotation(FFF)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 2
    )
    private float gravityphysicslib$applyZeroGravityCameraRoll(float roll) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Camera camera = (Camera) (Object) this;
        if (player == null || camera.entity() != player
                || !GravityConfig.get().zeroGravityCameraRoll()) {
            return roll;
        }
        if (!player.isAlive() || player.isNoGravity() || player.isSpectator()
                || player.isPassenger() || player.isSleeping() || player.isFallFlying()
                || player.getAbilities().flying || player.isInWater() || player.isInLava()
                || !GravityManager.INSTANCE.isZeroGravity(player)) {
            return roll;
        }
        UUID uuid = player.getUUID();
        float age = player.tickCount
                + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return roll + ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), age);
    }
}
