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
                        Double terminalVelocity, boolean zeroGravity,
                        Float postureYaw, Float posturePitch, Float postureRoll,
                        Float postureYawRate, Float posturePitchRate,
                        Float postureRollRate, Orientation orientation) {
        /**
         * Optional player rigid-body attitude: quaternion (x, y, z, w) and
         * body-axis angular velocity (wx, wy, wz) in degrees per tick.
         */
        public record Orientation(float x, float y, float z, float w,
                                  float wx, float wy, float wz) {
            public Orientation {
                if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                        || !Float.isFinite(w) || !Float.isFinite(wx)
                        || !Float.isFinite(wy) || !Float.isFinite(wz)) {
                    throw new IllegalArgumentException("Invalid synced orientation");
                }
                double lengthSqr = (double) x * x + (double) y * y
                        + (double) z * z + (double) w * w;
                if (!(lengthSqr > 1.0E-4)) {
                    throw new IllegalArgumentException("Invalid synced orientation");
                }
            }
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                     Double terminalVelocity, boolean zeroGravity,
                     Float postureYaw, Float posturePitch, Float postureRoll,
                     Float postureYawRate, Float posturePitchRate,
                     Float postureRollRate) {
            this(entityId, customGravity, gravity, noAirDrag, terminalVelocity, zeroGravity,
                    postureYaw, posturePitch, postureRoll,
                    postureYawRate, posturePitchRate, postureRollRate, null);
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                     Double terminalVelocity, boolean zeroGravity,
                     Float postureYaw, Float posturePitch, Float postureRoll) {
            this(entityId, customGravity, gravity, noAirDrag, terminalVelocity, zeroGravity,
                    postureYaw, posturePitch, postureRoll, null, null, null, null);
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                     Double terminalVelocity, boolean zeroGravity) {
            this(entityId, customGravity, gravity, noAirDrag, terminalVelocity, zeroGravity,
                    null, null, null, null, null, null, null);
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag,
                     Double terminalVelocity) {
            this(entityId, customGravity, gravity, noAirDrag, terminalVelocity, false,
                    null, null, null, null, null, null, null);
        }

        public Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag) {
            this(entityId, customGravity, gravity, noAirDrag, null, false,
                    null, null, null, null, null, null, null);
        }

        public Entry {
            if (terminalVelocity != null
                    && (!Double.isFinite(terminalVelocity) || terminalVelocity < 0.0
                    || terminalVelocity > GravityPhysics.MAX_TERMINAL_VELOCITY)) {
                throw new IllegalArgumentException(
                        "Invalid terminal velocity: " + terminalVelocity);
            }
            boolean hasAnyPosture = postureYaw != null || posturePitch != null || postureRoll != null;
            boolean hasAllPosture = postureYaw != null && posturePitch != null && postureRoll != null;
            if (hasAnyPosture && (!hasAllPosture
                    || !Float.isFinite(postureYaw) || !Float.isFinite(posturePitch)
                    || !Float.isFinite(postureRoll))) {
                throw new IllegalArgumentException("Invalid synced mob posture");
            }
            boolean hasAnyRate = postureYawRate != null || posturePitchRate != null
                    || postureRollRate != null;
            boolean hasAllRates = postureYawRate != null && posturePitchRate != null
                    && postureRollRate != null;
            if (hasAnyRate && (!hasAllRates || !hasAllPosture
                    || !Float.isFinite(postureYawRate) || !Float.isFinite(posturePitchRate)
                    || !Float.isFinite(postureRollRate))) {
                throw new IllegalArgumentException("Invalid synced mob angular rate");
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
            boolean hasPosture = entry.postureYaw() != null;
            buffer.writeBoolean(hasPosture);
            if (hasPosture) {
                buffer.writeFloat(entry.postureYaw());
                buffer.writeFloat(entry.posturePitch());
                buffer.writeFloat(entry.postureRoll());
            }
            boolean hasRates = entry.postureYawRate() != null;
            buffer.writeBoolean(hasRates);
            if (hasRates) {
                buffer.writeFloat(entry.postureYawRate());
                buffer.writeFloat(entry.posturePitchRate());
                buffer.writeFloat(entry.postureRollRate());
            }
            boolean hasOrientation = entry.orientation() != null;
            buffer.writeBoolean(hasOrientation);
            if (hasOrientation) {
                GravitySyncPayload.Entry.Orientation orientation = entry.orientation();
                buffer.writeFloat(orientation.x());
                buffer.writeFloat(orientation.y());
                buffer.writeFloat(orientation.z());
                buffer.writeFloat(orientation.w());
                buffer.writeFloat(orientation.wx());
                buffer.writeFloat(orientation.wy());
                buffer.writeFloat(orientation.wz());
            }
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
            Float postureYaw = null;
            Float posturePitch = null;
            Float postureRoll = null;
            if (buffer.readBoolean()) {
                postureYaw = buffer.readFloat();
                posturePitch = buffer.readFloat();
                postureRoll = buffer.readFloat();
            }
            Float postureYawRate = null;
            Float posturePitchRate = null;
            Float postureRollRate = null;
            if (buffer.readBoolean()) {
                postureYawRate = buffer.readFloat();
                posturePitchRate = buffer.readFloat();
                postureRollRate = buffer.readFloat();
            }
            GravitySyncPayload.Entry.Orientation orientation = null;
            if (buffer.readBoolean()) {
                orientation = new GravitySyncPayload.Entry.Orientation(
                        buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                        buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                        buffer.readFloat());
            }
            entries.add(new Entry(entityId, customGravity, gravity, noAirDrag,
                    terminalVelocity, zeroGravity, postureYaw, posturePitch, postureRoll,
                    postureYawRate, posturePitchRate, postureRollRate, orientation));
        }
        return new GravitySyncPayload(entries, defaultTerminalVelocity);
    }
}
