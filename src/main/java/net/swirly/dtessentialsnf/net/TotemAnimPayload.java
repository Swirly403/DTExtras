package net.swirly.dtessentialsnf.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record TotemAnimPayload(ItemStack stack) implements CustomPacketPayload {
    public static final Type<TotemAnimPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("dtessentialsnf", "totem_anim"));

    // NOTE: Use RegistryFriendlyByteBuf here (1.21), not FriendlyByteBuf
    public static final StreamCodec<RegistryFriendlyByteBuf, TotemAnimPayload> STREAM_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.map(TotemAnimPayload::new, TotemAnimPayload::stack);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
