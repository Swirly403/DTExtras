package net.swirly.dtessentialsnf.lives;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.UUID;

public class LivesApi {
    public static final int STARTING_LIVES = 3;
    public static final int MAX_LIVES = 3;

    public static int get(ServerPlayer p) {
        return LivesSavedData.getFor(p).getLives(p.getUUID());
    }

    public static void ensureDefault(ServerPlayer p) {
        var data = LivesSavedData.getFor(p);
        UUID id = p.getUUID();
        // Initialize only once on first join; do NOT resurrect players who reached 0
        if (!data.contains(id)) {
            data.setLives(id, STARTING_LIVES);
            LivesScoreboard.update(p);
        }
    }

    public static void set(ServerPlayer p, int value) {
        // clamp 0..MAX_LIVES
        if (value < 0) value = 0;
        if (value > MAX_LIVES) value = MAX_LIVES;

        LivesSavedData.getFor(p).setLives(p.getUUID(), value);
        LivesScoreboard.update(p);
    }

    public static void add(ServerPlayer p, int delta) {
        set(p, get(p) + delta); // set() clamps and updates scoreboard
    }

    public static void enforceSpectatorIfDead(ServerPlayer p) {
        if (get(p) <= 0 && p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            p.setGameMode(GameType.SPECTATOR);
        }
    }
}
