package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

public record PurseDepositAllPayload(int slot) implements CustomPacketPayload {
    public static final Type<PurseDepositAllPayload> TYPE =
            new Type<>(ResourceLocation.parse(DTEssentials.MODID + ":purse_deposit_all"));

    public static final StreamCodec<FriendlyByteBuf, PurseDepositAllPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeVarInt(p.slot),
            buf -> new PurseDepositAllPayload(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
