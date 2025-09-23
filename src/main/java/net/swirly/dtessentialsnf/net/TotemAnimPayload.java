package net.swirly.dtessentialsnf.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.swirly.dtessentialsnf.DTEssentials;

public record TotemAnimPayload(ItemStack stack) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<TotemAnimPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(DTEssentials.MODID, "totem_anim")
            );

    // Use the vanilla ItemStack codec (it’s RegistryFriendlyByteBuf-based), then map to our record, hell yeah.
    public static final StreamCodec<RegistryFriendlyByteBuf, TotemAnimPayload> STREAM_CODEC =
            ItemStack.STREAM_CODEC.map(TotemAnimPayload::new, TotemAnimPayload::stack);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
