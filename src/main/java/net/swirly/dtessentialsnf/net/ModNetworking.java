package net.swirly.dtessentialsnf.net;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.item.CoinPurseItem;

public final class ModNetworking {
    private static boolean REGISTERED = false;
    private ModNetworking() {}

    public static void register(final RegisterPayloadHandlersEvent event) {
        if (REGISTERED) return;
        REGISTERED = true;

        PayloadRegistrar r = event.registrar("1");

        r.playToClient(
                TotemAnimPayload.TYPE,
                TotemAnimPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var mc = Minecraft.getInstance();
                    if (mc.gameRenderer != null) mc.gameRenderer.displayItemActivation(payload.stack());
                })
        );

        r.playToServer(
                PurseWithdrawPayload.TYPE,
                PurseWithdrawPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var p = ctx.player();
                    var menu = p.containerMenu;
                    int i = payload.slot();
                    if (i < 0 || i >= menu.slots.size()) return;
                    var purse = menu.getSlot(i).getItem();
                    if (!(purse.getItem() instanceof CoinPurseItem)) return;
                    if (payload.all()) CoinPurseItem.withdrawAll(purse, p);
                    else CoinPurseItem.withdrawOneStack(purse, p);
                    menu.broadcastChanges();
                })
        );

        r.playToServer(
                PurseDepositAllPayload.TYPE,
                PurseDepositAllPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var p = ctx.player();
                    var menu = p.containerMenu;
                    int i = payload.slot();
                    if (i < 0 || i >= menu.slots.size()) return;
                    var purse = menu.getSlot(i).getItem();
                    if (!(purse.getItem() instanceof CoinPurseItem)) return;
                    CoinPurseItem.depositAllFromInventory(purse, p);
                    menu.broadcastChanges();
                })
        );
    }
}
