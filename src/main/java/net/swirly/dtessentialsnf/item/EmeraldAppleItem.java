package net.swirly.dtessentialsnf.item;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class EmeraldAppleItem extends Item {
    // Base food props don’t matter much since we hard-set to full afterward,
    // but keep it reasonable so it still counts as edible.
    private static final FoodProperties FOOD = new FoodProperties.Builder()
            .nutrition(4)
            .saturationModifier(0.3f)
            .alwaysEdible()
            .build();

    public EmeraldAppleItem(Properties props) {
        super(props.food(FOOD));
    }

    // Always show enchantment glint
    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // Let vanilla consume the item and apply base food first.
        ItemStack result = super.finishUsingItem(stack, level, entity);

        // Random status effect (server-side)
        if (!level.isClientSide && entity != null) {
            ServerLevel srv = (ServerLevel) level;
            RandomSource rng = srv.getRandom();

            Registry<MobEffect> reg = level.registryAccess().registryOrThrow(Registries.MOB_EFFECT);
            var pick = reg.getRandom(rng); // Optional<Holder.Reference<MobEffect>> in your mappings
            if (pick.isPresent()) {
                Holder<MobEffect> holder = pick.get();
                MobEffect effect = holder.value();
                MobEffectCategory cat = effect.getCategory();

                // Longer durations per your last tweak
                int min, max;
                switch (cat) {
                    case HARMFUL -> { min = 160; max = 300; }    // ~8–15s
                    case NEUTRAL -> { min = 300; max = 700; }    // ~15–35s
                    default       -> { min = 600; max = 1800; }  // ~30–90s
                }
                int duration = min + rng.nextInt(Math.max(1, max - min + 1));
                int amplifier = (cat != MobEffectCategory.HARMFUL && rng.nextFloat() < 0.25f) ? 1 : 0;

                entity.addEffect(new MobEffectInstance(holder, duration, amplifier, false, true, true));
            }
        }

        // Hard-fill hunger/saturation AFTER vanilla processing so it ends up full.
        if (entity instanceof Player player) {
            var fd = player.getFoodData();
            // These setters exist in the common Neo mappings; if your env differs, tell me and I’ll swap to an add/eat fallback.
            fd.setFoodLevel(20);
            fd.setSaturation(20.0f);
        }

        return result;
    }
}
