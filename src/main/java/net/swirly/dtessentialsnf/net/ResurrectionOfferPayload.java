package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

import java.util.List;
import java.util.UUID;

public record ResurrectionOfferPayload(UUID reviverId, List<String> choices) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ResurrectionOfferPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "resurrection_offer")
            );

    public static final StreamCodec<FriendlyByteBuf, ResurrectionOfferPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.reviverId);
                        buf.writeCollection(p.choices, FriendlyByteBuf::writeUtf);
                    },
                    buf -> new ResurrectionOfferPayload(
                            buf.readUUID(),
                            buf.readList(FriendlyByteBuf::readUtf)
                    )
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
