package net.swirly.dtessentialsnf;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent; // <-- use this
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import net.swirly.dtessentialsnf.block.ModBlocks;
import net.swirly.dtessentialsnf.blockentity.ModBlockEntities;
import net.swirly.dtessentialsnf.client.ShopScreen;
import net.swirly.dtessentialsnf.client.render.ShopRenderer;
import net.swirly.dtessentialsnf.client.render.ShopRendererCreative;
import net.swirly.dtessentialsnf.coin.CoinPickupEvents;
import net.swirly.dtessentialsnf.item.ModCreativeModeTabs;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.loot.ModLootInjection;
import net.swirly.dtessentialsnf.menu.ModMenus;
import net.swirly.dtessentialsnf.net.ModNetworking;
import net.swirly.dtessentialsnf.debug.ResurrectionDebug; // <-- add debug hook import
import org.slf4j.Logger;

@Mod(DTEssentials.MODID)
public class DTEssentials {
    public static final String MODID = "dtessentialsnf";
    private static final Logger LOGGER = LogUtils.getLogger();

    public DTEssentials(IEventBus modEventBus, ModContainer modContainer) {
        // lifecycle
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(ModNetworking::register); // payloads

        // forge bus
        NeoForge.EVENT_BUS.register(this);

        // registries
        ModCreativeModeTabs.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModMenus.register(modEventBus);

        // config
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        // --- resurrection singleplayer test command (/revive_offer_here)
        ResurrectionDebug.init();
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModLootInjection.register();
            CoinPickupEvents.register(); // pickup-only purse deposit behavior
        });
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        // items are added via ModCreativeModeTabs
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // no-op
    }

    // CLIENT REGISTRATION
    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientBus {

        @SubscribeEvent
        public static void onRegisterScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenus.SHOP_MENU.get(), ShopScreen::new);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.SHOP.get(),          ctx -> new ShopRenderer());
            event.registerBlockEntityRenderer(ModBlockEntities.SHOP_CREATIVE.get(), ctx -> new ShopRendererCreative());
        }
    }
}
