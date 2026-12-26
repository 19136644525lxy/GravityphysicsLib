package github.yifei.gravityphysicslib.client;

/**
 * Extra client render-state fields used for zero-gravity visual tumbling.
 * Only the client mixin implements this interface.
 */
public interface TumbleRenderState {
    boolean gravityphysicslib$isTumbling();

    void gravityphysicslib$setTumbling(boolean tumbling);

    float gravityphysicslib$tumblePitch();

    float gravityphysicslib$tumbleRoll();

    float gravityphysicslib$tumbleYaw();

    void gravityphysicslib$setTumbleAngles(float pitch, float roll, float yaw);

    boolean gravityphysicslib$hasTumbleQuaternion();

    float gravityphysicslib$tumbleQuatX();

    float gravityphysicslib$tumbleQuatY();

    float gravityphysicslib$tumbleQuatZ();

    float gravityphysicslib$tumbleQuatW();

    void gravityphysicslib$setTumbleQuaternion(float x, float y, float z, float w);

    void gravityphysicslib$clearTumbleQuaternion();

    float gravityphysicslib$tumbleSpinX();

    float gravityphysicslib$tumbleSpinY();

    float gravityphysicslib$tumbleSpinZ();

    void gravityphysicslib$setTumbleAngularVelocity(float x, float y, float z);

    /** True when the quaternion holds the full world-space body attitude. */
    boolean gravityphysicslib$isFullBodyPose();

    void gravityphysicslib$setFullBodyPose(boolean fullBodyPose);
}
