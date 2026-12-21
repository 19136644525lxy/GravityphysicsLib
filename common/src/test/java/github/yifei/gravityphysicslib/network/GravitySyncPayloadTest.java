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
}
