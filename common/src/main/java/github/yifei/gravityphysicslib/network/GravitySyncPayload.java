package github.yifei.gravityphysicslib.network;

import github.yifei.gravityphysicslib.GravityPhysicsLib;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-to-client snapshot of gravity data. Physics for living entities is
 * driven by attribute modifiers, while this snapshot carries the zero-gravity
 * flag used by client-side rendering and the non-living overrides.
 */
public record GravitySyncPayload(List<Entry> entries,
                                 double defaultTerminalVelocity) implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 200_000;

    public record Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                        Double terminalVelocity, boolean zeroGravity) {
        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                     Double terminalVelocity) {
            this(entityId, customGravity, gravity, noAirDrag, terminalVelocity, false);
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag) {
            this(entityId, customGravity, gravity, noAirDrag, null, false);
        }

        public Entry {
            if (terminalVelocity != null
                    && (!Double.isFinite(terminalVelocity) || terminalVelocity < 0.0
                    || terminalVelocity > GravityPhysics.MAX_TERMINAL_VELOCITY)) {
                throw new IllegalArgumentException(
                        "Invalid terminal velocity: " + terminalVelocity);
            }
        }
    }

    public static final Type<GravitySyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(GravityPhysicsLib.MOD_ID, "gravity_sync"));

    /**
     * FriendlyByteBuf is a supertype of RegistryFriendlyByteBuf, so this codec
     * can be registered through Architectury's S2C API.
     */
    public static final StreamCodec<FriendlyByteBuf, GravitySyncPayload> CODEC =
            StreamCodec.of(GravitySyncPayload::encode, GravitySyncPayload::decode);

    public GravitySyncPayload {
        entries = List.copyOf(entries);
        if (!Double.isFinite(defaultTerminalVelocity) || defaultTerminalVelocity < 0.0
                || defaultTerminalVelocity > GravityPhysics.MAX_TERMINAL_VELOCITY) {
            throw new IllegalArgumentException(
                    "Invalid default terminal velocity: " + defaultTerminalVelocity);
        }
    }

    public GravitySyncPayload(List<Entry> entries) {
        this(entries, 0.0);
    }

    /** Shared empty snapshot used when gravity is inactive. */
    public static final GravitySyncPayload EMPTY = new GravitySyncPayload(List.of(), 0.0);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, GravitySyncPayload payload) {
        buffer.writeDouble(payload.defaultTerminalVelocity);
        buffer.writeVarInt(payload.entries.size());
        for (Entry entry : payload.entries) {
            buffer.writeUUID(entry.entityId());
            buffer.writeBoolean(entry.customGravity());
            if (entry.customGravity()) {
                buffer.writeDouble(entry.gravity());
            }
            buffer.writeBoolean(entry.noAirDrag());
            buffer.writeBoolean(entry.terminalVelocity() != null);
            if (entry.terminalVelocity() != null) {
                buffer.writeDouble(entry.terminalVelocity());
            }
            buffer.writeBoolean(entry.zeroGravity());
        }
    }

    private static GravitySyncPayload decode(FriendlyByteBuf buffer) {
        double defaultTerminalVelocity = buffer.readDouble();
        int size = buffer.readVarInt();
        if (size < 0 || size > MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid gravity sync entry count: " + size);
        }
        List<Entry> entries = new ArrayList<>(Math.min(size, 1024));
        for (int index = 0; index < size; index++) {
            UUID entityId = buffer.readUUID();
            boolean customGravity = buffer.readBoolean();
            double gravity = customGravity ? buffer.readDouble() : 0.0;
            if (customGravity && (!Double.isFinite(gravity) || gravity < 0.0)) {
                throw new IllegalArgumentException("Invalid synced gravity: " + gravity);
            }
            boolean noAirDrag = buffer.readBoolean();
            Double terminalVelocity = buffer.readBoolean() ? buffer.readDouble() : null;
            boolean zeroGravity = buffer.readBoolean();
            entries.add(new Entry(entityId, customGravity, gravity, noAirDrag,
                    terminalVelocity, zeroGravity));
        }
        return new GravitySyncPayload(entries, defaultTerminalVelocity);
    }
}
