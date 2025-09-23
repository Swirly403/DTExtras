package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

import java.util.UUID;

public record ResurrectionChoicePayload(int choiceIndex, UUID reviverId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ResurrectionChoicePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "resurrection_choice")
            );

    public static final StreamCodec<FriendlyByteBuf, ResurrectionChoicePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.choiceIndex);
                        buf.writeUUID(p.reviverId);
                    },
                    buf -> new ResurrectionChoicePayload(buf.readVarInt(), buf.readUUID())
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
