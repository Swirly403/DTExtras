package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

import java.util.UUID;

public record ResurrectionOfferPayload(UUID reviver, String reviverName) implements CustomPacketPayload {
    public static final Type<ResurrectionOfferPayload> TYPE =
            new Type<>(ResourceLocation.parse(DTEssentials.MODID + ":resurrection_offer"));

    public static final StreamCodec<FriendlyByteBuf, ResurrectionOfferPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.reviver);
                buf.writeUtf(p.reviverName, 64);
            },
            buf -> new ResurrectionOfferPayload(buf.readUUID(), buf.readUtf(64))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
