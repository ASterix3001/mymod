package com.automatongrind;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public class SettingsScreen extends Screen {
    private static final String[] CORNERS = {"Top left", "Top right", "Bottom left", "Bottom right"};
    private static final String[] SIZES = {"Small", "Normal", "Large"};
    private final Runnable resetStats;

    public SettingsScreen(Runnable resetStats) {
        super(Component.literal("Automaton Grinder Settings"));
        this.resetStats = resetStats;
    }

    @Override
    protected void init() {
        int left = width / 2 - 154;
        int right = width / 2 + 4;
        int top = Math.max(32, height / 2 - 80);

        option(left, top, () -> "Tracker: " + onOff(Config.hud), () -> Config.hud = !Config.hud);
        option(left, top + 24, () -> "Position: " + CORNERS[Config.corner], () -> Config.corner = (Config.corner + 1) % 4);
        option(left, top + 48, () -> "Size: " + SIZES[Config.size], () -> Config.size = (Config.size + 1) % 3);
        option(left, top + 72, () -> "Waypoints: " + onOff(Config.waypoints), () -> Config.waypoints = !Config.waypoints);
        option(left, top + 96, () -> "Waypoint color: " + Waypoints.COLOR_NAMES[Config.color],
                () -> Config.color = (Config.color + 1) % 4);

        option(right, top, () -> "Part animation: " + onOff(Config.partAnim), () -> Config.partAnim = !Config.partAnim);
        option(right, top + 24, () -> "Rare drop animation: " + onOff(Config.rareAnim), () -> Config.rareAnim = !Config.rareAnim);
        option(right, top + 48, () -> "Throw animation: " + onOff(Config.throwAnim), () -> Config.throwAnim = !Config.throwAnim);
        option(right, top + 72, () -> "Sounds: " + onOff(Config.sound), () -> Config.sound = !Config.sound);
        option(right, top + 96, () -> "Test animation", () -> {
            onClose();
            DropAnimation.test();
        });

        option(left, top + 120, () -> "Respawn timer: " + (Config.respawn == 0 ? "Auto" : Config.respawn * 30 + "s"),
                () -> Config.respawn = (Config.respawn + 1) % 5);

        option(right, top + 120, () -> "Merge radius: " + (Config.merge + 1) * 5 + " blocks",
                () -> Config.merge = (Config.merge + 1) % 4);

        option(left, top + 144, () -> "Add waypoint here", () -> {
            if (minecraft.player != null) Waypoints.add(minecraft.player.position());
        });
        option(right, top + 144, () -> "Clear waypoints", Waypoints::clear);
        option(left, top + 168, () -> "Reset stats", resetStats);
        option(right, top + 168, () -> "Done", this::onClose);
    }

    private void option(int x, int y, Supplier<String> label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), button -> {
            action.run();
            button.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 150, 20).build());
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.centeredText(font, "Automaton Grinder Settings", width / 2, Math.max(14, height / 2 - 100), 0xFF55FFFF);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
