package net.swirly.dtessentialsnf.lives;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

public class LivesScoreboard {
    private static final String OBJECTIVE_NAME = "dtLives";

    public static void update(ServerPlayer player) {
        Scoreboard sb = player.getScoreboard();

        Objective obj = sb.getObjective(OBJECTIVE_NAME);
        if (obj == null) {
            NumberFormat format = new StyledFormat(Style.EMPTY); // plain integer display
            obj = sb.addObjective(
                    OBJECTIVE_NAME,
                    ObjectiveCriteria.DUMMY,
                    Component.literal("Lives"),
                    ObjectiveCriteria.RenderType.INTEGER,
                    false,
                    format
            );
        }

        // In 1.21, need a ScoreHolder + call set(int)
        ScoreHolder holder = ScoreHolder.forNameOnly(player.getScoreboardName());
        sb.getOrCreatePlayerScore(holder, obj)
                .set(LivesApi.get(player));
    }
}
