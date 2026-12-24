package github.yifei.gravityphysicslib.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravitySyncPayloadTest {
    @Test
    void roundTripsEntityGravityAndDragFlags() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload payload = new GravitySyncPayload(List.of(
                    new GravitySyncPayload.Entry(
                            UUID.fromString("00000000-0000-0000-0000-000000000001"),
                            true, 0.024525, true, 0.3, true),
                    new GravitySyncPayload.Entry(
                            UUID.fromString("00000000-0000-0000-0000-000000000002"),
                            false, 0.0, true, null, false)
            ), 0.6);
            GravitySyncPayload.CODEC.encode(buffer, payload);

            GravitySyncPayload decoded = GravitySyncPayload.CODEC.decode(buffer);

            assertEquals(payload, decoded);
            assertEquals(GravitySyncPayload.TYPE, decoded.type());
            assertEquals("gravityphysicslib:gravity_sync", GravitySyncPayload.TYPE.id().toString());
            assertEquals(0.6, decoded.defaultTerminalVelocity());
        } finally {
            buffer.release();
        }
    }

    @Test
    void roundTripsAnEmptySnapshot() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload payload = new GravitySyncPayload(List.of());
            GravitySyncPayload.CODEC.encode(buffer, payload);

            assertTrue(GravitySyncPayload.CODEC.decode(buffer).entries().isEmpty());
        } finally {
            buffer.release();
        }
    }

    @Test
    void roundTripsSyncedPostureAndRejectsPartialPosture() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload.Entry entry = new GravitySyncPayload.Entry(
                    UUID.fromString("00000000-0000-0000-0000-000000000003"),
                    false, 0.0, true, null, true, 12.5F, -30.0F, 45.25F);
            GravitySyncPayload payload = new GravitySyncPayload(List.of(entry));
            GravitySyncPayload.CODEC.encode(buffer, payload);

            GravitySyncPayload decoded = GravitySyncPayload.CODEC.decode(buffer);

            assertEquals(payload, decoded);
            assertEquals(12.5F, decoded.entries().getFirst().postureYaw());
            assertEquals(-30.0F, decoded.entries().getFirst().posturePitch());
            assertEquals(45.25F, decoded.entries().getFirst().postureRoll());
        } finally {
            buffer.release();
        }

        assertThrows(IllegalArgumentException.class, () -> new GravitySyncPayload.Entry(
                UUID.randomUUID(), false, 0.0, false, null, true,
                10.0F, null, 20.0F));
        assertThrows(IllegalArgumentException.class, () -> new GravitySyncPayload.Entry(
                UUID.randomUUID(), false, 0.0, false, null, true,
                Float.NaN, 0.0F, 0.0F));
    }

    @Test
    void rejectsInvalidEntryCountsAndGravityValues() {
        FriendlyByteBuf countBuffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            countBuffer.writeDouble(0.0);
            countBuffer.writeVarInt(-1);
            assertThrows(IllegalArgumentException.class, () -> GravitySyncPayload.CODEC.decode(countBuffer));
        } finally {
            countBuffer.release();
        }

        FriendlyByteBuf gravityBuffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload.CODEC.encode(gravityBuffer, new GravitySyncPayload(List.of(
                    new GravitySyncPayload.Entry(UUID.randomUUID(), true, Double.NaN, false))));
            assertThrows(IllegalArgumentException.class,
                    () -> GravitySyncPayload.CODEC.decode(gravityBuffer));
        } finally {
            gravityBuffer.release();
        }

        FriendlyByteBuf terminalBuffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            terminalBuffer.writeDouble(0.0);
            terminalBuffer.writeVarInt(1);
            terminalBuffer.writeUUID(UUID.randomUUID());
            terminalBuffer.writeBoolean(false);
            terminalBuffer.writeBoolean(false);
            terminalBuffer.writeBoolean(true);
            terminalBuffer.writeDouble(-1.0);
            terminalBuffer.writeBoolean(false);
            terminalBuffer.writeBoolean(false);
            terminalBuffer.writeBoolean(false);
            terminalBuffer.writeBoolean(false);
            assertThrows(IllegalArgumentException.class,
                    () -> GravitySyncPayload.CODEC.decode(terminalBuffer));
        } finally {
            terminalBuffer.release();
        }

        assertThrows(IllegalArgumentException.class,
                () -> new GravitySyncPayload(List.of(), 1000.1));
        assertThrows(IllegalArgumentException.class,
                () -> new GravitySyncPayload.Entry(UUID.randomUUID(), false, 0.0, false, -0.1));
    }

    @Test
    void roundTripsSyncedAngularRatesAndRejectsInvalidCombinations() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload.Entry entry = new GravitySyncPayload.Entry(
                    UUID.fromString("00000000-0000-0000-0000-000000000004"),
                    false, 0.0, true, null, true,
                    12.5F, -30.0F, 45.25F, 0.1F, -0.2F, 0.3F);
            GravitySyncPayload payload = new GravitySyncPayload(List.of(entry));
            GravitySyncPayload.CODEC.encode(buffer, payload);

            GravitySyncPayload decoded = GravitySyncPayload.CODEC.decode(buffer);

            assertEquals(payload, decoded);
            GravitySyncPayload.Entry first = decoded.entries().getFirst();
            assertEquals(0.1F, first.postureYawRate());
            assertEquals(-0.2F, first.posturePitchRate());
            assertEquals(0.3F, first.postureRollRate());
        } finally {
            buffer.release();
        }

        assertThrows(IllegalArgumentException.class, () -> new GravitySyncPayload.Entry(
                UUID.randomUUID(), false, 0.0, false, null, true,
                10.0F, 20.0F, 30.0F, 0.1F, null, 0.3F));
        assertThrows(IllegalArgumentException.class, () -> new GravitySyncPayload.Entry(
                UUID.randomUUID(), false, 0.0, false, null, true,
                null, null, null, 0.1F, 0.2F, 0.3F));
        assertThrows(IllegalArgumentException.class, () -> new GravitySyncPayload.Entry(
                UUID.randomUUID(), false, 0.0, false, null, true,
                10.0F, 20.0F, 30.0F, Float.NaN, 0.2F, 0.3F));
    }

    @Test
    void roundTripsRigidBodyOrientationAndRejectsInvalidValues() {
        GravitySyncPayload.Entry.Orientation orientation =
                new GravitySyncPayload.Entry.Orientation(
                        0.0F, 0.0F, 0.38268343F, 0.92387953F, 0.05F, -0.07F, 1.8F);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GravitySyncPayload payload = new GravitySyncPayload(List.of(
                    new GravitySyncPayload.Entry(
                            UUID.fromString("00000000-0000-0000-0000-000000000005"),
                            false, 0.0, true, null, true,
                            12.5F, -30.0F, 45.25F, 0.05F, -0.07F, 1.8F, orientation)));
            GravitySyncPayload.CODEC.encode(buffer, payload);

            GravitySyncPayload decoded = GravitySyncPayload.CODEC.decode(buffer);

            assertEquals(payload, decoded);
            assertEquals(orientation, decoded.entries().getFirst().orientation());
            assertEquals(1.8F, decoded.entries().getFirst().orientation().wz());
        } finally {
            buffer.release();
        }

        assertThrows(IllegalArgumentException.class,
                () -> new GravitySyncPayload.Entry.Orientation(
                        0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class,
                () -> new GravitySyncPayload.Entry.Orientation(
                        Float.NaN, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class,
                () -> new GravitySyncPayload.Entry.Orientation(
                        0.0F, 0.0F, 0.0F, 1.0F, 0.0F, Float.POSITIVE_INFINITY, 0.0F));
    }
}
