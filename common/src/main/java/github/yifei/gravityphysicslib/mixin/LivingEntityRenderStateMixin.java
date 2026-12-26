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
    @Unique
    private boolean gravityphysicslib$hasTumbleQuaternion;
    @Unique
    private float gravityphysicslib$tumbleQuatX;
    @Unique
    private float gravityphysicslib$tumbleQuatY;
    @Unique
    private float gravityphysicslib$tumbleQuatZ;
    @Unique
    private float gravityphysicslib$tumbleQuatW;
    @Unique
    private float gravityphysicslib$tumbleSpinX;
    @Unique
    private float gravityphysicslib$tumbleSpinY;
    @Unique
    private float gravityphysicslib$tumbleSpinZ;
    @Unique
    private boolean gravityphysicslib$fullBodyPose;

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

    @Override
    public boolean gravityphysicslib$hasTumbleQuaternion() {
        return gravityphysicslib$hasTumbleQuaternion;
    }

    @Override
    public float gravityphysicslib$tumbleQuatX() {
        return gravityphysicslib$tumbleQuatX;
    }

    @Override
    public float gravityphysicslib$tumbleQuatY() {
        return gravityphysicslib$tumbleQuatY;
    }

    @Override
    public float gravityphysicslib$tumbleQuatZ() {
        return gravityphysicslib$tumbleQuatZ;
    }

    @Override
    public float gravityphysicslib$tumbleQuatW() {
        return gravityphysicslib$tumbleQuatW;
    }

    @Override
    public void gravityphysicslib$setTumbleQuaternion(float x, float y, float z, float w) {
        gravityphysicslib$hasTumbleQuaternion = true;
        gravityphysicslib$tumbleQuatX = x;
        gravityphysicslib$tumbleQuatY = y;
        gravityphysicslib$tumbleQuatZ = z;
        gravityphysicslib$tumbleQuatW = w;
    }

    @Override
    public void gravityphysicslib$clearTumbleQuaternion() {
        gravityphysicslib$hasTumbleQuaternion = false;
    }

    @Override
    public float gravityphysicslib$tumbleSpinX() {
        return gravityphysicslib$tumbleSpinX;
    }

    @Override
    public float gravityphysicslib$tumbleSpinY() {
        return gravityphysicslib$tumbleSpinY;
    }

    @Override
    public float gravityphysicslib$tumbleSpinZ() {
        return gravityphysicslib$tumbleSpinZ;
    }

    @Override
    public void gravityphysicslib$setTumbleAngularVelocity(float x, float y, float z) {
        gravityphysicslib$tumbleSpinX = x;
        gravityphysicslib$tumbleSpinY = y;
        gravityphysicslib$tumbleSpinZ = z;
    }

    @Override
    public boolean gravityphysicslib$isFullBodyPose() {
        return gravityphysicslib$fullBodyPose;
    }

    @Override
    public void gravityphysicslib$setFullBodyPose(boolean fullBodyPose) {
        gravityphysicslib$fullBodyPose = fullBodyPose;
    }
}
