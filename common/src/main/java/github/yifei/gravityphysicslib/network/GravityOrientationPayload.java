package github.yifei.gravityphysicslib.network;

import github.yifei.gravityphysicslib.GravityPhysicsLib;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server body attitude for a zero-gravity player. The quaternion
 * (x, y, z, w) is steered directly by the local player and the angular rates
 * (wx, wy, wz, degrees per tick) drive secondary limb animation on remote
 * clients.
 */
public record GravityOrientationPayload(float x, float y, float z, float w,
                                        float wx, float wy, float wz)
        implements CustomPacketPayload {
    public static final Type<GravityOrientationPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(GravityPhysicsLib.MOD_ID, "gravity_orientation"));

    /**
     * FriendlyByteBuf is a supertype of RegistryFriendlyByteBuf, so this codec
     * can be registered through Architectury's C2S API.
     */
    public static final StreamCodec<FriendlyByteBuf, GravityOrientationPayload> CODEC =
            StreamCodec.of(GravityOrientationPayload::encode, GravityOrientationPayload::decode);

    public GravityOrientationPayload {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                || !Float.isFinite(w) || !Float.isFinite(wx)
                || !Float.isFinite(wy) || !Float.isFinite(wz)) {
            throw new IllegalArgumentException("Invalid player orientation");
        }
        double lengthSqr = (double) x * x + (double) y * y
                + (double) z * z + (double) w * w;
        if (!(lengthSqr > 1.0E-4)) {
            throw new IllegalArgumentException("Invalid player orientation");
        }
    }

    public static GravityOrientationPayload of(ZeroGravityOrientation.Pose pose) {
        ZeroGravityOrientation.Pose value = ZeroGravityOrientation.normalized(pose);
        return new GravityOrientationPayload(value.x(), value.y(), value.z(), value.w(),
                value.wx(), value.wy(), value.wz());
    }

    public ZeroGravityOrientation.Pose toPose() {
        return ZeroGravityOrientation.normalized(
                new ZeroGravityOrientation.Pose(x, y, z, w, wx, wy, wz));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, GravityOrientationPayload payload) {
        buffer.writeFloat(payload.x);
        buffer.writeFloat(payload.y);
        buffer.writeFloat(payload.z);
        buffer.writeFloat(payload.w);
        buffer.writeFloat(payload.wx);
        buffer.writeFloat(payload.wy);
        buffer.writeFloat(payload.wz);
    }

    private static GravityOrientationPayload decode(FriendlyByteBuf buffer) {
        return new GravityOrientationPayload(
                buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat());
    }
}
