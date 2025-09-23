package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

import java.util.List;

public record ResurrectionOfferPayload(List<String> choices) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ResurrectionOfferPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "resurrection_offer")
                    // If your mappings don’t have fromNamespaceAndPath:
                    // ResourceLocation.parse(DTEssentials.MODID + ":resurrection_offer")
            );

    // ---- Stream codec (don’t use CustomPacketPayload.codec here) ----
    public static ResurrectionOfferPayload read(FriendlyByteBuf buf) {
        List<String> choices = buf.readList(FriendlyByteBuf::readUtf);
        return new ResurrectionOfferPayload(choices);
    }

    public static void write(FriendlyByteBuf buf, ResurrectionOfferPayload payload) {
        buf.writeCollection(payload.choices, FriendlyByteBuf::writeUtf);
    }

    public static final StreamCodec<FriendlyByteBuf, ResurrectionOfferPayload> STREAM_CODEC =
            StreamCodec.of(ResurrectionOfferPayload::write, ResurrectionOfferPayload::read);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public List<String> getChoices() { return choices; }
}
