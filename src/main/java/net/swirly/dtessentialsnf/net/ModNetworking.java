package net.swirly.dtessentialsnf.net;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.client.ResurrectionChoiceScreen;
import net.swirly.dtessentialsnf.item.CoinPurseItem;
import net.swirly.dtessentialsnf.lives.LivesApi;

public final class ModNetworking {
    private static boolean REGISTERED = false;
    private ModNetworking() {}

    public static void register(final RegisterPayloadHandlersEvent event) {
        if (REGISTERED) return;
        REGISTERED = true;

        PayloadRegistrar r = event.registrar("1");

        // === Totem animation (clientbound) ===
        r.playToClient(TotemAnimPayload.TYPE, TotemAnimPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var mc = Minecraft.getInstance();
                    if (mc.player == null) return;
                    mc.gameRenderer.displayItemActivation(payload.stack());
                })
        );

        // === Resurrection offer (clientbound) ===
        r.playToClient(ResurrectionOfferPayload.TYPE, ResurrectionOfferPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    var mc = Minecraft.getInstance();
                    if (mc.player == null) return;
                    mc.setScreen(new ResurrectionChoiceScreen(payload.reviver(), payload.reviverName()));
                })
        );

        // === Resurrection choice (serverbound) ===
        r.playToServer(ResurrectionChoicePayload.TYPE, ResurrectionChoicePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer target)) return;

                    ServerPlayer reviver = target.server.getPlayerList().getPlayer(payload.reviver());
                    boolean toReviver = (payload.choice() == ResurrectionChoicePayload.TO_REVIVER) && reviver != null;

                    ServerLevel destLevel;
                    double x, y, z;
                    float yaw, pitch;

                    if (toReviver) {
                        destLevel = reviver.serverLevel();
                        x = reviver.getX(); y = reviver.getY(); z = reviver.getZ();
                        yaw = reviver.getYRot(); pitch = reviver.getXRot();
                    } else {
                        destLevel = target.server.getLevel(Level.OVERWORLD);
                        if (destLevel == null) destLevel = target.server.overworld();
                        var spawn = destLevel.getSharedSpawnPos();
                        x = spawn.getX() + 0.5; y = spawn.getY(); z = spawn.getZ() + 0.5;
                        yaw = destLevel.getSharedSpawnAngle(); pitch = 0f;
                    }

                    // Ensure at least 1 life, revive, and move
                    LivesApi.set(target, Math.max(1, LivesApi.get(target)));
                    target.setGameMode(GameType.SURVIVAL);
                    target.teleportTo(destLevel, x, y, z, yaw, pitch);

                    target.displayClientMessage(Component.literal("You have been revived and now have 1 life."), true);
                    if (reviver != null) {
                        reviver.displayClientMessage(Component.literal("Revived " + target.getGameProfile().getName() + "."), true);
                    }
                })
        );

        // === Purse: withdraw (serverbound) ===
        r.playToServer(PurseWithdrawPayload.TYPE, PurseWithdrawPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer p)) return;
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

        // === Purse: deposit all (serverbound) ===
        r.playToServer(PurseDepositAllPayload.TYPE, PurseDepositAllPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer p)) return;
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
