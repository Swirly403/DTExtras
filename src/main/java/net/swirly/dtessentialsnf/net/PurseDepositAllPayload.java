package net.swirly.dtessentialsnf.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.swirly.dtessentialsnf.DTEssentials;

/**
 * Client -> Server: "Deposit coins (context: slotId)". If you want "all",
 * send a sentinel like -1 from the client and handle that on the server.
 */
public record PurseDepositAllPayload(int slotId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PurseDepositAllPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    // 1.20.5+/1.21 public ctor is gone; use fromNamespaceAndPath or parse
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "purse_deposit_all")
                    // Fallback if your mappings lack fromNamespaceAndPath:
                    // ResourceLocation.parse(DTEssentials.MODID + ":purse_deposit_all")
            );

    public static final StreamCodec<FriendlyByteBuf, PurseDepositAllPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeVarInt(p.slotId),
                    buf -> new PurseDepositAllPayload(buf.readVarInt())
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
