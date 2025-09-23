package net.swirly.dtessentialsnf.resurrection;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Single source of truth for resurrection UI choices. */
public final class ResurrectionOffers {
    private ResurrectionOffers() {}

    /** Always return the standard two-choice menu, matching server behavior. */
    public static List<String> standardChoices(ServerPlayer player) {
        // 0 -> "Respawn at Reviver" (teleport to the reviver)
        // 1 -> "Respawn at World Spawn"
        return List.of("Respawn at Reviver", "Respawn at World Spawn");
    }
}
