package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Client -> Server: Withdraw from purse.
 * Fields:
 * - slotId: which slot to yank from
 * - all: whether to withdraw the whole stack/amount from that slot
 */
public record PurseWithdrawPayload(int slotId, boolean all) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PurseWithdrawPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    // 1.20.5+/1.21 style; swap to ResourceLocation.parse(...) if needed
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "purse_withdraw")
            );

    public static final StreamCodec<FriendlyByteBuf, PurseWithdrawPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.slotId);
                        buf.writeBoolean(p.all);
                    },
                    buf -> new PurseWithdrawPayload(buf.readVarInt(), buf.readBoolean())
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
