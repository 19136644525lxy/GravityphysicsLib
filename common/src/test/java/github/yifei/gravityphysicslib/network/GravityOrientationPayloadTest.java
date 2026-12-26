package github.yifei.gravityphysicslib.network;

import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GravityOrientationPayloadTest {
    @Test
    void roundTripsFullBodyAttitudeAndRates() {
        ZeroGravityOrientation.Pose pose = new ZeroGravityOrientation.Pose(
                0.1F, -0.2F, 0.3F, 0.92736185F, 1.25F, -2.5F, 3.75F);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravityOrientationPayload payload = GravityOrientationPayload.of(pose);
            GravityOrientationPayload.CODEC.encode(buffer, payload);
            assertEquals(payload, GravityOrientationPayload.CODEC.decode(buffer));
            assertEquals(payload.toPose(), GravityOrientationPayload.of(payload.toPose()).toPose());
            assertEquals("gravityphysicslib:gravity_orientation",
                    GravityOrientationPayload.TYPE.id().toString());
            assertEquals(GravityOrientationPayload.TYPE, payload.type());
        } finally {
            buffer.release();
        }
    }

    @Test
    void normalizesPoseAndRejectsInvalidValues() {
        ZeroGravityOrientation.Pose normalized = GravityOrientationPayload.of(
                new ZeroGravityOrientation.Pose(0.0F, 0.0F, 3.0F, 4.0F,
                        0.0F, 0.0F, 1.5F)).toPose();
        assertEquals(0.6F, normalized.z(), 1.0E-5F);
        assertEquals(0.8F, normalized.w(), 1.0E-5F);
        assertEquals(1.0F, normalized.z() * normalized.z() + normalized.w() * normalized.w(),
                1.0E-5F);

        assertThrows(IllegalArgumentException.class, () -> new GravityOrientationPayload(
                0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> new GravityOrientationPayload(
                Float.NaN, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> new GravityOrientationPayload(
                0.0F, 0.0F, 0.0F, 1.0F, 0.0F, Float.POSITIVE_INFINITY, 0.0F));
    }

    @Test
    void decodeRejectsAnInvalidWireQuaternion() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (int index = 0; index < 4; index++) {
                buffer.writeFloat(0.0F);
            }
            buffer.writeFloat(0.0F);
            buffer.writeFloat(Float.NaN);
            buffer.writeFloat(0.0F);
            assertThrows(IllegalArgumentException.class,
                    () -> GravityOrientationPayload.CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
