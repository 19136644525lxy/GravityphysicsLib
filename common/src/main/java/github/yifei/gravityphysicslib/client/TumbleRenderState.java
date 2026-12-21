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
}
