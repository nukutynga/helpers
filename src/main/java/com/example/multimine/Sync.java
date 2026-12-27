package com.example.multimine;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client tells the server whether the mining key is active and which settings to use. */
public record Sync(boolean active, Config config) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<Sync> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("multimine", "sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.of(
            (buf, sync) -> {
                buf.writeBoolean(sync.active);
                for (Option o : Option.values()) buf.writeVarInt(sync.config.get(o));
            },
            buf -> {
                boolean active = buf.readBoolean();
                Config config = new Config();
                for (Option o : Option.values()) config.set(o, buf.readVarInt());
                return new Sync(active, config);
            });

    @Override
    public CustomPacketPayload.Type<Sync> type() {
        return TYPE;
    }
}
