package github.yifei.gravityphysicslib.mixin;

import github.yifei.gravityphysicslib.client.TumbleRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements TumbleRenderState {
    @Unique
    private boolean gravityphysicslib$tumbling;
    @Unique
    private float gravityphysicslib$tumblePitch;
    @Unique
    private float gravityphysicslib$tumbleRoll;
    @Unique
    private float gravityphysicslib$tumbleYaw;

    @Override
    public boolean gravityphysicslib$isTumbling() {
        return gravityphysicslib$tumbling;
    }

    @Override
    public void gravityphysicslib$setTumbling(boolean tumbling) {
        gravityphysicslib$tumbling = tumbling;
    }

    @Override
    public float gravityphysicslib$tumblePitch() {
        return gravityphysicslib$tumblePitch;
    }

    @Override
    public float gravityphysicslib$tumbleRoll() {
        return gravityphysicslib$tumbleRoll;
    }

    @Override
    public float gravityphysicslib$tumbleYaw() {
        return gravityphysicslib$tumbleYaw;
    }

    @Override
    public void gravityphysicslib$setTumbleAngles(float pitch, float roll, float yaw) {
        gravityphysicslib$tumblePitch = pitch;
        gravityphysicslib$tumbleRoll = roll;
        gravityphysicslib$tumbleYaw = yaw;
    }
}
