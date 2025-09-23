package net.swirly.dtessentialsnf.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.net.ResurrectionChoicePayload;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Resurrection choice screen.
 * Accepts (offerId, packedChoices) to match your existing call site.
 * packedChoices is a single String where options are joined with "|".
 */
public class ResurrectionChoiceScreen extends Screen {

    private final UUID offerId;
    private final List<String> choices;
    private final List<Button> buttons = new ArrayList<>();

    public ResurrectionChoiceScreen(UUID offerId, String packedChoices) {
        super(Component.literal("Choose Your Fate"));
        this.offerId = offerId;
        if (packedChoices == null || packedChoices.isEmpty()) {
            this.choices = List.of("OK");
        } else {
            this.choices = new ArrayList<>(Arrays.asList(packedChoices.split("\\|", -1)));
        }
    }

    @Override
    protected void init() {
        buttons.clear();
        this.clearWidgets();

        final int w = 180;
        final int h = 20;
        final int x = this.width / 2 - (w / 2);

        int totalHeight = choices.size() * (h + 6);
        int y = Math.max(30, this.height / 2 - totalHeight / 2);

        for (int i = 0; i < choices.size(); i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(choices.get(i)), btn -> choose(idx))
                    .bounds(x, y, w, h)
                    .build();
            this.addRenderableWidget(b);
            buttons.add(b);
            y += h + 6;
        }

        if (choices.isEmpty()) {
            Button close = Button.builder(Component.literal("Close"), btn -> onClose())
                    .bounds(x, y, w, h)
                    .build();
            this.addRenderableWidget(close);
        }
    }

    private void choose(int index) {
        PacketDistributor.sendToServer(new ResurrectionChoicePayload(index));
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx, mouseX, mouseY, partialTick);
        gfx.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
