package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

import java.util.UUID;

public record ResurrectionChoicePayload(UUID reviver, int choice) implements CustomPacketPayload {
    public static final int TO_REVIVER = 0;
    public static final int TO_SPAWN   = 1;

    public static final Type<ResurrectionChoicePayload> TYPE =
            new Type<>(ResourceLocation.parse(DTEssentials.MODID + ":resurrection_choice"));

    public static final StreamCodec<FriendlyByteBuf, ResurrectionChoicePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.reviver);
                buf.writeVarInt(p.choice);
            },
            buf -> new ResurrectionChoicePayload(buf.readUUID(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
