package github.yifei.gravityphysicslib.network;

import github.yifei.gravityphysicslib.GravityPhysicsLib;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-to-client snapshot of gravity data for non-living entities.
 * Living entities are synchronized by the vanilla attribute packet.
 */
public record GravitySyncPayload(List<Entry> entries) implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 200_000;

    public record Entry(UUID entityId, boolean customGravity, double gravity, boolean noAirDrag) {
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
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, GravitySyncPayload payload) {
        buffer.writeVarInt(payload.entries.size());
        for (Entry entry : payload.entries) {
            buffer.writeUUID(entry.entityId());
            buffer.writeBoolean(entry.customGravity());
            if (entry.customGravity()) {
                buffer.writeDouble(entry.gravity());
            }
            buffer.writeBoolean(entry.noAirDrag());
        }
    }

    private static GravitySyncPayload decode(FriendlyByteBuf buffer) {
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
            entries.add(new Entry(entityId, customGravity, gravity, noAirDrag));
        }
        return new GravitySyncPayload(entries);
    }
}
