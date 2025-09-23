package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Client -> Server: player picked a resurrection option.
 * Keep it dead simple: send the chosen index (0..n-1).
 */
public record ResurrectionChoicePayload(int choiceIndex) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ResurrectionChoicePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    // 1.20.5+/1.21 style ctor; if mappings lack this, swap to ResourceLocation.parse(...)
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "resurrection_choice")
            );

    public static final StreamCodec<FriendlyByteBuf, ResurrectionChoicePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeVarInt(p.choiceIndex),
                    buf -> new ResurrectionChoicePayload(buf.readVarInt())
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
