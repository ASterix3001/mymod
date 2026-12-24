package com.automatongrind;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One animation at a time: the item pops in spinning, with a burst of sparks and light rays. */
public final class DropAnimation {
    private static ItemStack icon = ItemStack.EMPTY;
    private static String title = "";
    private static String name = "";
    private static boolean rare;
    private static long start;

    private DropAnimation() {}

    /** The player dropped an item. */
    public static void thrown(ItemStack stack) {
        if (!Config.throwAnim) return;
        String itemName = stack.getHoverName().getString();
        boolean eye = itemName.contains("Summoning Eye");
        // Do not let an ordinary drop cut off a rare one that is still playing.
        if (!eye && rare && System.currentTimeMillis() - start < 3500) return;
        play(stack.copy(), eye ? "SUMMONING EYE" : "DROPPED", itemName, eye);
    }

    /** The game announced a rare drop in chat. */
    public static void loot(String itemName) {
        if (!Config.rareAnim) return;
        ItemStack stack = new ItemStack(itemName.contains("Summoning Eye") ? Items.ENDER_EYE : Items.NETHER_STAR);
        play(stack, "RARE DROP!", itemName, true);
    }

    /** A new Automaton part arrived in the inventory. */
    public static void part(ItemStack stack) {
        if (!Config.partAnim) return;
        play(stack.copy(), "AUTOMATON PART!", stack.getHoverName().getString(), true);
    }

    /** Always plays, even when animations are switched off. */
    public static void test() {
        play(new ItemStack(Items.ENDER_EYE), "RARE DROP!", "Summoning Eye", true);
    }

    private static void play(ItemStack stack, String newTitle, String itemName, boolean isRare) {
        icon = stack;
        title = newTitle;
        name = itemName;
        rare = isRare;
        start = System.currentTimeMillis();
        if (!Config.sound) return;
        Minecraft.getInstance().getSoundManager().play(isRare
                ? SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f)
                : SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.4f));
    }

    public static void render(GuiGraphicsExtractor graphics) {
        if (icon.isEmpty()) return;
        float length = rare ? 3500f : 1400f;
        float t = (System.currentTimeMillis() - start) / length;
        if (t >= 1f) {
            icon = ItemStack.EMPTY;
            return;
        }
        Minecraft client = Minecraft.getInstance();
        int cx = client.getWindow().getGuiScaledWidth() / 2;
        int cy = client.getWindow().getGuiScaledHeight() / 3;
        int alpha = Math.max(8, (int) (255 * Math.min(1f, (1f - t) * 4f)));
        int color = rare ? 0xC45CFF : 0x55FFFF;
        float time = t * length / 1000f;

        // Light rays turning behind the item
        if (rare) {
            for (int i = 0; i < 12; i++) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(cx, cy);
                graphics.pose().rotate((float) (i * Math.PI / 6) + time);
                graphics.fill(18, -1, 62, 1, argb(alpha / 2, i % 2 == 0 ? 0xFFD700 : color));
                graphics.pose().popMatrix();
            }
        }

        // Sparks flying outwards
        int sparks = rare ? 40 : 14;
        float spread = 1f - (float) Math.pow(1f - Math.min(1f, t * 2f), 3);
        for (int i = 0; i < sparks; i++) {
            double angle = i * 2.399963;
            float distance = spread * (30 + (i * 17) % (rare ? 90 : 35));
            int x = cx + (int) (Math.cos(angle) * distance);
            int y = cy + (int) (Math.sin(angle) * distance + 40 * t * t);
            int size = 1 + i % 3;
            graphics.fill(x, y, x + size, y + size, argb(alpha, i % 3 == 0 ? 0xFFFFFF : color));
        }

        // The item: pops in with an overshoot, then wobbles
        float p = Math.min(1f, t * 5f) - 1f;
        float pop = 1f + 2.7f * p * p * p + 1.7f * p * p;
        float spin = (float) ((1f - Math.min(1f, t * 3f)) * Math.PI * 4 + Math.sin(time * 5) * 0.15);
        float scale = Math.max(0.01f, pop * (rare ? 3.5f : 2f));
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().rotate(spin);
        graphics.pose().scale(scale, scale);
        graphics.item(icon, -8, -8);
        graphics.pose().popMatrix();

        graphics.centeredText(client.font, title, cx, cy + 36, argb(alpha, rare ? 0xFFD700 : color));
        graphics.centeredText(client.font, name, cx, cy + 48, argb(alpha, 0xFFFFFF));
    }

    private static int argb(int alpha, int rgb) {
        return (alpha << 24) | rgb;
    }
}
