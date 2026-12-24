package com.automatongrind;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Crystal Hollows is generated anew in every lobby, so spots are learned as you play:
 * only an Automaton you can actually see is remembered. Nothing is shown through walls
 * until you have seen it yourself.
 */
public final class Waypoints {
    public static final String[] COLOR_NAMES = {"Aqua", "Gold", "Green", "Pink"};
    private static final int[] COLORS = {0xFF55FFFF, 0xFFFFAA00, 0xFF55FF55, 0xFFFF55FF};
    private static final List<Vec3> SPOTS = new ArrayList<>();
    private static Object level;

    private Waypoints() {}

    public static int count() {
        return SPOTS.size();
    }

    public static void clear() {
        SPOTS.clear();
    }

    /** Returns false if there is already a waypoint close by. */
    public static boolean add(Vec3 spot) {
        for (Vec3 other : SPOTS) {
            if (other.distanceTo(spot) < 8) return false;
        }
        if (SPOTS.size() >= 60) SPOTS.remove(0);
        SPOTS.add(spot);
        return true;
    }

    public static void tick(Minecraft client) {
        if (client.level != level) {
            level = client.level;
            SPOTS.clear();
        }
        if (client.level == null || client.player == null || client.player.tickCount % 10 != 0) return;
        for (Entity entity : client.level.entitiesForRendering()) {
            Component tag = entity.getCustomName();
            if (tag == null) continue;
            String name = tag.getString();
            // Mob name tags carry a heart; NPCs and items do not.
            if (name.contains("Automaton") && name.contains("\u2764") && client.player.hasLineOfSight(entity)) {
                add(new Vec3(entity.getX(), entity.getY() - 1, entity.getZ()));
            }
        }
    }

    /** Distance to the closest waypoint, or -1 if there are none. */
    public static int nearest(LocalPlayer player) {
        double best = -1;
        for (Vec3 spot : SPOTS) {
            double d = spot.distanceTo(player.getEyePosition(1f));
            if (best < 0 || d < best) best = d;
        }
        return (int) best;
    }

    public static void render(GuiGraphicsExtractor graphics, float partial) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (!Config.waypoints || player == null) return;

        double yaw = Math.toRadians(player.getViewYRot(partial));
        double pitch = Math.toRadians(player.getViewXRot(partial));
        Vec3 eye = player.getEyePosition(partial);
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        double focal = height / 2.0 / Math.tan(Math.toRadians(client.options.fov().get()) / 2.0);
        int color = COLORS[Config.color];

        for (Vec3 spot : SPOTS) {
            double dx = spot.x - eye.x, dy = spot.y - eye.y, dz = spot.z - eye.z;
            double depth = dx * fx + dy * fy + dz * fz;
            if (depth < 0.5) continue;
            int x = (int) (width / 2.0 + (dx * rx + dz * rz) / depth * focal);
            int y = (int) (height / 2.0 - (dx * ux + dy * uy + dz * uz) / depth * focal);
            if (x < 0 || x > width || y < 0 || y > height) continue;
            for (int i = -4; i <= 4; i++) {
                int half = 4 - Math.abs(i);
                graphics.fill(x - half, y + i, x + half + 1, y + i + 1, color);
            }
            int distance = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
            graphics.centeredText(client.font, "Automaton " + distance + "m", x, y + 7, color);
        }
    }
}
