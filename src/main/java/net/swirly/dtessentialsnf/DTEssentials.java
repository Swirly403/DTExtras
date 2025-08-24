package net.swirly.dtessentialsnf;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.swirly.dtessentialsnf.coin.CoinEvents;
import net.swirly.dtessentialsnf.item.ModCreativeModeTabs;
import net.swirly.dtessentialsnf.item.ModItems;
import net.swirly.dtessentialsnf.loot.ModLootInjection;
import org.slf4j.Logger;

// The value here should match an entry in META-INF/neoforge.mods.toml
@Mod(DTEssentials.MODID)
public class DTEssentials {
    public static final String MODID = "dtessentialsnf";
    private static final Logger LOGGER = LogUtils.getLogger();

    // FML will inject IEventBus and ModContainer here
    public DTEssentials(IEventBus modEventBus, ModContainer modContainer) {
        // Lifecycle listeners
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreative);

        // Register for global (game) events
        NeoForge.EVENT_BUS.register(this);

        // Registries
        ModCreativeModeTabs.register(modEventBus);
        ModItems.register(modEventBus);

        // Config
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Defer to work queue so registries are ready
        event.enqueueWork(() -> {
            ModLootInjection.register(); // adds coins/totems into vanilla loot tables
            CoinEvents.register();       // auto-collect & least-change coin purse logic
        });
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        // Your items are organized via ModCreativeModeTabs; keep this if you need per-tab tweaks.
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Server-start hooks (optional)
    }

    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // Client-side init (optional)
        }
    }
}
