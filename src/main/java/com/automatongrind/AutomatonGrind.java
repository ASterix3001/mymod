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
    private boolean showHud = true;
    private long sessionStart;
    private ItemStack held = ItemStack.EMPTY;
    private int heldCount;
    private int dropKeyTicks;

    @Override
    public void onInitializeClient() {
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
            drawTracker(graphics);
            DropAnimation.render(graphics);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommands.literal("ag")
                        .then(ClientCommands.literal("reset").executes(context -> {
                            sessionStart = 0;
                            for (int i = 0; i < PARTS.length; i++) gained[i] = 0;
                            context.getSource().sendFeedback(Component.literal("Automaton tracker reset."));
                            return 1;
                        }))
                        .then(ClientCommands.literal("hud").executes(context -> {
                            showHud = !showHud;
                            context.getSource().sendFeedback(Component.literal("Tracker " + (showHud ? "shown." : "hidden.")));
                            return 1;
                        }))
                        .then(ClientCommands.literal("test").executes(context -> {
                            DropAnimation.loot("Summoning Eye");
                            return 1;
                        }))));
    }

    private void tick(Minecraft client) {
        if (client.player == null) return;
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
        if (!showHud || client.getCurrentServer() == null
                || !client.getCurrentServer().ip.toLowerCase(Locale.ROOT).contains("hypixel")) return;

        int total = 0;
        int sets = Integer.MAX_VALUE;
        for (int i = 0; i < PARTS.length; i++) {
            total += gained[i];
            sets = Math.min(sets, have[i]);
        }
        long seconds = sessionStart == 0 ? 0 : (System.currentTimeMillis() - sessionStart) / 1000;
        String rate = seconds < 60 ? "..." : String.valueOf(Math.round(total * 3600.0 / seconds));

        graphics.fill(4, 4, 184, 4 + 12 * (PARTS.length + 3) + 4, 0x90000000);
        graphics.text(client.font, "Automaton Grinder", 9, 9, 0xFF55FFFF, true);
        for (int i = 0; i < PARTS.length; i++) {
            String line = PARTS[i] + ": " + have[i] + " (+" + gained[i] + ")";
            graphics.text(client.font, line, 9, 21 + 12 * i, have[i] > 0 ? 0xFF55FF55 : 0xFFFF5555, true);
        }
        graphics.text(client.font, "Full sets in inventory: " + sets, 9, 21 + 12 * PARTS.length, 0xFFFFD700, true);
        graphics.text(client.font, String.format("%d:%02d  |  parts/hour: %s", seconds / 60, seconds % 60, rate),
                9, 33 + 12 * PARTS.length, 0xFFFFFFFF, true);
    }
}
