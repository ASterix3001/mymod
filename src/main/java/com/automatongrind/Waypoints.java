package com.automatongrind;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.List;

/**
 * Crystal Hollows is generated anew in every lobby, so spots are learned as you play:
 * only an Automaton you can actually see is remembered. Nothing is shown through walls
 * until you have seen it yourself.
 *
 * The game is not told when an Automaton respawns, so the countdown is an estimate.
 */
public final class Waypoints {
    public static final String[] COLOR_NAMES = {"Aqua", "Gold", "Green", "Pink"};
    private static final int[] COLORS = {0xFF55FFFF, 0xFFFFAA00, 0xFF55FF55, 0xFFFF55FF};
    private static final List<Spot> SPOTS = new ArrayList<>();
    /** Automatons currently being watched, by entity id. */
    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    /** Used by the Auto setting until a respawn has been timed. */
    private static int learnedSeconds = 90;
    private static Object level;

    private Waypoints() {}

    public static int count() {
        return SPOTS.size();
    }

    public static void clear() {
        SPOTS.clear();
        SEEN.clear();
    }

    public static void add(Vec3 position) {
        spotAt(position);
    }

    /** The waypoint close to this position, creating one if needed. */
    private static Spot spotAt(Vec3 position) {
        for (Spot spot : SPOTS) {
            if (spot.pos.distanceTo(position) <= (Config.merge + 1) * 5) return spot;
        }
        if (SPOTS.size() >= 60) SPOTS.remove(0);
        Spot spot = new Spot(position);
        SPOTS.add(spot);
        return spot;
    }

    public static void tick(Minecraft client) {
        if (client.level != level) {
            level = client.level;
            clear();
        }
        if (client.level == null || client.player == null || client.player.tickCount % 5 != 0) return;
        long now = System.currentTimeMillis();

        for (Entity entity : client.level.entitiesForRendering()) {
            Component tag = entity.getCustomName();
            if (tag == null) continue;
            String name = tag.getString();
            // Mob name tags carry a heart; NPCs and items do not.
            if (!name.contains("Automaton") || !name.contains("\u2764") || SEEN.containsKey(entity.getId())
                    || !client.player.hasLineOfSight(entity)) continue;
            Vec3 position = new Vec3(entity.getX(), entity.getY() - 1, entity.getZ());
            Spot spot = spotAt(position);
            if (spot.diedAt > 0) {
                long seconds = (now - spot.diedAt) / 1000;
                // Only learn from a respawn the player stayed close enough to watch.
                if (spot.watched && seconds >= 20 && seconds <= 240) learnedSeconds = (int) seconds;
                spot.diedAt = 0;
            }
            SEEN.put(entity.getId(), new Seen(spot, position));
        }

        Iterator<Map.Entry<Integer, Seen>> it = SEEN.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Seen> entry = it.next();
            Seen seen = entry.getValue();
            Entity entity = client.level.getEntity(entry.getKey().intValue());
            if (entity != null && entity.isAlive()) {
                seen.last = new Vec3(entity.getX(), entity.getY(), entity.getZ());
                continue;
            }
            // Gone while nearby means killed; far away it has only unloaded.
            if (seen.last.distanceTo(client.player.getEyePosition(1f)) < 32) {
                seen.spot.diedAt = now;
                seen.spot.watched = true;
            }
            it.remove();
        }

        for (Spot spot : SPOTS) {
            if (spot.pos.distanceTo(client.player.getEyePosition(1f)) > 40) spot.watched = false;
        }
    }

    /** Distance to the closest waypoint, or -1 if there are none. */
    public static int nearest(LocalPlayer player) {
        double best = -1;
        for (Spot spot : SPOTS) {
            double d = spot.pos.distanceTo(player.getEyePosition(1f));
            if (best < 0 || d < best) best = d;
        }
        return (int) best;
    }

    private static String timer(Spot spot) {
        if (spot.diedAt == 0) return null;
        int total = Config.respawn == 0 ? learnedSeconds : Config.respawn * 30;
        long left = total - (System.currentTimeMillis() - spot.diedAt) / 1000;
        return left > 0 ? String.format("~%d:%02d", left / 60, left % 60) : "Should be up";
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

        for (Spot waypoint : SPOTS) {
            Vec3 spot = waypoint.pos;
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
            String time = timer(waypoint);
            if (time != null) graphics.centeredText(client.font, time, x, y - 15, 0xFFFFFF55);
        }
    }

    private static final class Spot {
        final Vec3 pos;
        long diedAt;
        boolean watched;

        Spot(Vec3 pos) {
            this.pos = pos;
        }
    }

    private static final class Seen {
        final Spot spot;
        Vec3 last;

        Seen(Spot spot, Vec3 last) {
            this.spot = spot;
            this.last = last;
        }
    }
}
