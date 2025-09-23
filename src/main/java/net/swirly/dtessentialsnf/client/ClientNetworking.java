package net.swirly.dtessentialsnf.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.client.screen.ResurrectionChoiceScreen;
import net.swirly.dtessentialsnf.net.*;

import java.util.UUID;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientNetworking {
    private ClientNetworking() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar(DTEssentials.MODID).versioned("1");

        // S -> C (real handlers)
        reg.playToClient(ResurrectionOfferPayload.TYPE, ResurrectionOfferPayload.STREAM_CODEC,
                ClientNetworking::handleResurrectionOfferOnClient);
        reg.playToClient(TotemAnimPayload.TYPE, TotemAnimPayload.STREAM_CODEC,
                ClientNetworking::handleTotemAnimOnClient);

        // C -> S (client registers channels too; no-op handlers)
        reg.playToServer(PurseDepositAllPayload.TYPE,    PurseDepositAllPayload.STREAM_CODEC,    ClientNetworking::noopServerbound);
        reg.playToServer(PurseWithdrawPayload.TYPE,      PurseWithdrawPayload.STREAM_CODEC,      ClientNetworking::noopServerbound);
        reg.playToServer(ResurrectionChoicePayload.TYPE, ResurrectionChoicePayload.STREAM_CODEC, ClientNetworking::noopServerbound);
    }

    private static void handleResurrectionOfferOnClient(final ResurrectionOfferPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            UUID reviver = payload.reviverId();
            String joinedChoices = String.join("|", payload.choices());
            mc.setScreen(new ResurrectionChoiceScreen(reviver, joinedChoices));
        });
    }

    private static void handleTotemAnimOnClient(final TotemAnimPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            mc.gameRenderer.displayItemActivation(payload.stack());
        });
    }

    private static void noopServerbound(final Object ignored, final IPayloadContext ctx) { }
}
