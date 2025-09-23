package net.swirly.dtessentialsnf.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.swirly.dtessentialsnf.DTEssentials;
import net.swirly.dtessentialsnf.net.ResurrectionOfferPayload;
import net.swirly.dtessentialsnf.net.TotemAnimPayload;
import net.swirly.dtessentialsnf.client.screen.ResurrectionChoiceScreen;

import java.util.UUID;

@EventBusSubscriber(modid = DTEssentials.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientNetworking {
    private ClientNetworking() {}

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar(DTEssentials.MODID).versioned("1");

        reg.playToClient(ResurrectionOfferPayload.TYPE, ResurrectionOfferPayload.STREAM_CODEC,
                ClientNetworking::handleResurrectionOfferOnClient);

        reg.playToClient(TotemAnimPayload.TYPE, TotemAnimPayload.STREAM_CODEC,
                ClientNetworking::handleTotemAnimOnClient);
    }

    private static void handleResurrectionOfferOnClient(final ResurrectionOfferPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            UUID offerId = UUID.randomUUID();
            String joinedChoices = String.join("|", payload.getChoices());
            mc.setScreen(new ResurrectionChoiceScreen(offerId, joinedChoices));
        });
    }

    private static void handleTotemAnimOnClient(final TotemAnimPayload payload, final IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            // show EXACT item from server (your mod totem), not vanilla fallback
            mc.gameRenderer.displayItemActivation(payload.stack());
        });
    }
}
