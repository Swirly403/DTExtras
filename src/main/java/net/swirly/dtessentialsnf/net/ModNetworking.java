package net.swirly.dtessentialsnf.net;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetworking {

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        // Protocol version string — bump if you change wire formats
        PayloadRegistrar registrar = event.registrar("1");

        /* -------------------- Client-bound: Totem animation -------------------- */
        // TotemAnimPayload.STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, TotemAnimPayload>
        registrar.playToClient(
                TotemAnimPayload.TYPE,
                TotemAnimPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.gameRenderer != null) {
                        // Show the vanilla “item activation” animation using the exact ItemStack
                        mc.gameRenderer.displayItemActivation(payload.stack());
                    }
                })
        );

        /* -------------------- Server-bound: Coin purse withdraw -------------------- */
        // PurseWithdrawPayload.CODEC: StreamCodec<FriendlyByteBuf, PurseWithdrawPayload>
        registrar.playToServer(
                PurseWithdrawPayload.TYPE,
                PurseWithdrawPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var player = ctx.player();
                    var menu = player.containerMenu;
                    int idx = payload.slot();
                    if (idx < 0 || idx >= menu.slots.size()) return;

                    var slot = menu.getSlot(idx);
                    var purse = slot.getItem();
                    if (!(purse.getItem() instanceof CoinPurseItem)) return;

                    if (payload.all()) {
                        CoinPurseItem.withdrawAll(purse, player);
                    } else {
                        CoinPurseItem.withdrawOneStack(purse, player);
                    }
                    menu.broadcastChanges();
                })
        );
    }
}
