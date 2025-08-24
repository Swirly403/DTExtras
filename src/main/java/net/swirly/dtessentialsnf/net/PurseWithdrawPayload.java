package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

public record PurseWithdrawPayload(int slot, boolean all) implements CustomPacketPayload {
    public static final Type<PurseWithdrawPayload> TYPE =
            new Type<>(ResourceLocation.parse(DTEssentials.MODID + ":purse_withdraw"));

    public static final StreamCodec<FriendlyByteBuf, PurseWithdrawPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.slot);
                buf.writeBoolean(p.all);
            },
            buf -> new PurseWithdrawPayload(buf.readVarInt(), buf.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
