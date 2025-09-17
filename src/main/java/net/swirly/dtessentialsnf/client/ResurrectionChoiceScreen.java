package net.swirly.dtessentialsnf.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.swirly.dtessentialsnf.net.ResurrectionChoicePayload;

import java.util.UUID;

public class ResurrectionChoiceScreen extends Screen {
    private final UUID reviver;
    private final String reviverName;

    public ResurrectionChoiceScreen(UUID reviver, String reviverName) {
        super(Component.literal("Revival Options"));
        this.reviver = reviver;
        this.reviverName = reviverName;
    }

    @Override
    protected void init() {
        int w = 200, h = 20;
        int x = (this.width - w) / 2;
        int y = this.height / 2 - 10;

        this.addRenderableWidget(Button.builder(Component.literal("Revive at " + reviverName),
                b -> choose(ResurrectionChoicePayload.TO_REVIVER)).bounds(x, y - 24, w, h).build());

        this.addRenderableWidget(Button.builder(Component.literal("Revive at World Spawn"),
                b -> choose(ResurrectionChoicePayload.TO_SPAWN)).bounds(x, y + 8, w, h).build());
    }

    private void choose(int choice) {
        PacketDistributor.sendToServer(new ResurrectionChoicePayload(reviver, choice));
        Minecraft.getInstance().setScreen(null);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        this.renderBackground(g, mouseX, mouseY, pt);
        super.render(g, mouseX, mouseY, pt);
        g.drawCenteredString(this.font, "Choose where to revive", this.width / 2, this.height / 2 - 48, 0xFFFFFF);
    }
}
