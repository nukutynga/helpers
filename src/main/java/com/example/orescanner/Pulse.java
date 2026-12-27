package com.example.orescanner;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Scan result sent from the server to the player. */
public record Pulse(int ticks, List<Hit> hits) implements CustomPacketPayload {
    public record Hit(BlockPos pos, int color) {}

    public static final CustomPacketPayload.Type<Pulse> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("orescanner", "pulse"));

    public static final StreamCodec<RegistryFriendlyByteBuf, Pulse> CODEC = StreamCodec.of(
            (buf, pulse) -> {
                buf.writeVarInt(pulse.ticks);
                buf.writeVarInt(pulse.hits.size());
                for (Hit hit : pulse.hits) {
                    buf.writeLong(hit.pos.asLong());
                    buf.writeInt(hit.color);
                }
            },
            buf -> {
                int ticks = buf.readVarInt();
                int size = buf.readVarInt();
                List<Hit> hits = new ArrayList<>();
                for (int i = 0; i < size; i++) hits.add(new Hit(BlockPos.of(buf.readLong()), buf.readInt()));
                return new Pulse(ticks, hits);
            });

    @Override
    public CustomPacketPayload.Type<Pulse> type() {
        return TYPE;
    }
}
