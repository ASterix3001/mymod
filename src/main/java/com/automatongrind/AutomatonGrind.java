package com.automatongrind;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutomatonGrind implements ClientModInitializer {
    private static final String[] PARTS = {
            "Electron Transmitter", "FTX 3070", "Robotron Reflector",
            "Superlite Motor", "Control Switch", "Synthetic Heart"
    };
    // Anchored at the start so other players cannot fake it by typing it in chat.
    private static final Pattern RARE_DROP = Pattern.compile(
            "^\\s*(?:(?:VERY |CRAZY )?RARE DROP!|PRAY TO RNGESUS DROP!|INSANE DROP!)\\s*(.+?)(?:\\s*\\(\\+.*)?$");

    private final int[] have = new int[PARTS.length];
    private final int[] gained = new int[PARTS.length];
    private boolean needBaseline = true;
    private boolean openMenu;
    private long sessionStart;
    private ItemStack held = ItemStack.EMPTY;
    private int heldCount;
    private int dropKeyTicks;

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.options.keyDrop.isDown()) dropKeyTicks = 3;
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            needBaseline = true;
            held = ItemStack.EMPTY;
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            Matcher m = RARE_DROP.matcher(message.getString().replaceAll("\u00a7.", ""));
            if (m.find()) DropAnimation.loot(m.group(1));
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("automatongrind", "hud"), (graphics, delta) -> {
            // Checked every frame as well, so a quick tap of the drop key is not missed.
            if (Minecraft.getInstance().options.keyDrop.isDown()) dropKeyTicks = 3;
            Waypoints.render(graphics, delta.getGameTimeDeltaPartialTick(false));
            drawTracker(graphics);
            DropAnimation.render(graphics);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            dispatcher.register(ClientCommands.literal("atgrinder").executes(context -> {
                openMenu = true; // opened next tick, after the chat box has closed
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("ag")
                    .then(ClientCommands.literal("reset").executes(context -> {
                        resetStats();
                        context.getSource().sendFeedback(Component.literal("Automaton tracker reset."));
                        return 1;
                    }))
                    .then(ClientCommands.literal("hud").executes(context -> {
                        Config.hud = !Config.hud;
                        Config.save();
                        context.getSource().sendFeedback(Component.literal("Tracker " + (Config.hud ? "shown." : "hidden.")));
                        return 1;
                    }))
                    .then(ClientCommands.literal("test").executes(context -> {
                        DropAnimation.test();
                        return 1;
                    })));
        });
    }

    private void resetStats() {
        sessionStart = 0;
        for (int i = 0; i < PARTS.length; i++) gained[i] = 0;
    }

    private void tick(Minecraft client) {
        Waypoints.tick(client);
        if (client.player == null) return;
        if (openMenu && client.gui.screen() == null) {
            openMenu = false;
            client.gui.setScreen(new SettingsScreen(this::resetStats));
        }
        boolean screenOpen = client.gui.screen() != null;

        // Hotbar drop: the held stack shrank right after the drop key was down.
        ItemStack now = client.player.getMainHandItem();
        if (dropKeyTicks > 0 && !screenOpen && !held.isEmpty()) {
            boolean gone = now.isEmpty();
            boolean fewer = !gone && now.getHoverName().getString().equals(held.getHoverName().getString())
                    && now.getCount() < heldCount;
            if (gone || fewer) {
                DropAnimation.thrown(held);
                dropKeyTicks = 0;
            }
        }
        if (dropKeyTicks > 0) dropKeyTicks--;
        held = now.copy();
        heldCount = now.getCount();

        // Count parts. While a menu is open, items being moved around are not new drops.
        int[] count = new int[PARTS.length];
        ItemStack[] found = new ItemStack[PARTS.length];
        for (ItemStack stack : client.player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString();
            for (int i = 0; i < PARTS.length; i++) {
                if (name.contains(PARTS[i])) {
                    count[i] += stack.getCount();
                    found[i] = stack;
                }
            }
        }
        for (int i = 0; i < PARTS.length; i++) {
            if (!needBaseline && !screenOpen && count[i] > have[i]) {
                gained[i] += count[i] - have[i];
                DropAnimation.part(found[i]);
                if (sessionStart == 0) sessionStart = System.currentTimeMillis();
            }
            have[i] = count[i];
        }
        // Wait until the server has filled the inventory before counting.
        if (client.player.tickCount > 100) needBaseline = false;
    }

    private void drawTracker(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        boolean inMenu = client.gui.screen() instanceof SettingsScreen;
        boolean onHypixel = client.getCurrentServer() != null
                && client.getCurrentServer().ip.toLowerCase(Locale.ROOT).contains("hypixel");
        if (client.player == null || !Config.hud || (!onHypixel && !inMenu)) return;

        int total = 0;
        int sets = Integer.MAX_VALUE;
        for (int i = 0; i < PARTS.length; i++) {
            total += gained[i];
            sets = Math.min(sets, have[i]);
        }
        long seconds = sessionStart == 0 ? 0 : (System.currentTimeMillis() - sessionStart) / 1000;
        String rate = seconds < 60 ? "..." : String.valueOf(Math.round(total * 3600.0 / seconds));
        int nearest = Waypoints.nearest(client.player);

        int w = 176;
        int h = 24 + 12 * PARTS.length + 44;
        float scale = new float[] {0.75f, 1f, 1.25f}[Config.size];
        int screenW = client.getWindow().getGuiScaledWidth();
        int screenH = client.getWindow().getGuiScaledHeight();
        float x = Config.corner % 2 == 0 ? 4 : screenW - w * scale - 4;
        float y = Config.corner < 2 ? 4 : screenH - h * scale - 4;

        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);

        graphics.fill(0, 0, w, h, 0xB0101018);
        graphics.fill(0, 0, w, 18, 0xD0183040);
        graphics.fill(0, 18, w, 19, 0xFF55FFFF);
        graphics.centeredText(client.font, "AUTOMATON GRINDER", w / 2, 5, 0xFF55FFFF);

        for (int i = 0; i < PARTS.length; i++) {
            int row = 24 + 12 * i;
            graphics.fill(6, row + 1, 11, row + 6, have[i] > 0 ? 0xFF55FF55 : 0xFFFF5555);
            graphics.text(client.font, PARTS[i], 16, row, 0xFFE0E0E0, true);
            right(graphics, client, String.valueOf(have[i]), w - 34, row, 0xFFFFFFFF);
            right(graphics, client, "+" + gained[i], w - 6, row, gained[i] > 0 ? 0xFF55FF55 : 0xFF808080);
        }

        int foot = 24 + 12 * PARTS.length + 2;
        graphics.fill(6, foot, w - 6, foot + 1, 0x60FFFFFF);
        graphics.text(client.font, "Full sets: " + sets, 6, foot + 6, 0xFFFFD700, true);
        right(graphics, client, String.format("%d:%02d", seconds / 60, seconds % 60), w - 6, foot + 6, 0xFFFFFFFF);
        graphics.text(client.font, "Parts per hour: " + rate, 6, foot + 18, 0xFFFFFFFF, true);
        String spots = nearest < 0 ? "Waypoints: none yet" : "Waypoints: " + Waypoints.count() + "  nearest " + nearest + "m";
        graphics.text(client.font, spots, 6, foot + 30, 0xFF55FFFF, true);
        graphics.pose().popMatrix();
    }

    private static void right(GuiGraphicsExtractor graphics, Minecraft client, String text, int x, int y, int color) {
        graphics.text(client.font, text, x - client.font.width(text), y, color, true);
    }
}
