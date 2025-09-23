package net.swirly.dtessentialsnf.resurrection;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class ResurrectionOffers {
    private ResurrectionOffers() {}

    /** Standard two-option UI used everywhere. */
    public static List<String> standardChoices(ServerPlayer player) {
        // you can make this dynamic later (e.g., hide "Bed" if no bed),
        // but keeping it constant matches your debug menu exactly.
        return List.of("Respawn at Bed", "Respawn at World Spawn");
    }
}
