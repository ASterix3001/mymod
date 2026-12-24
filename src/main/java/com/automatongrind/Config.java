package com.automatongrind;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings changed in /atgrinder, saved to config/automatongrind.properties. */
public final class Config {
    public static boolean hud = true;
    public static boolean waypoints = true;
    public static boolean partAnim = true;
    public static boolean rareAnim = true;
    public static boolean throwAnim = true;
    public static boolean sound = true;
    public static int corner = 0;
    public static int size = 1;
    public static int color = 0;
    /** 0 is Auto, otherwise steps of 30 seconds. */
    public static int respawn = 0;
    /** Waypoints closer than (merge + 1) * 5 blocks become one. */
    public static int merge = 0;

    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("automatongrind.properties");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader reader = Files.newBufferedReader(file())) {
            p.load(reader);
        } catch (IOException e) {
            return;
        }
        hud = bool(p, "hud");
        waypoints = bool(p, "waypoints");
        partAnim = bool(p, "partAnim");
        rareAnim = bool(p, "rareAnim");
        throwAnim = bool(p, "throwAnim");
        sound = bool(p, "sound");
        corner = number(p, "corner", 0, 4);
        size = number(p, "size", 1, 3);
        color = number(p, "color", 0, 4);
        respawn = number(p, "respawn", 0, 5);
        merge = number(p, "merge", 0, 4);
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("waypoints", String.valueOf(waypoints));
        p.setProperty("partAnim", String.valueOf(partAnim));
        p.setProperty("rareAnim", String.valueOf(rareAnim));
        p.setProperty("throwAnim", String.valueOf(throwAnim));
        p.setProperty("sound", String.valueOf(sound));
        p.setProperty("corner", String.valueOf(corner));
        p.setProperty("size", String.valueOf(size));
        p.setProperty("color", String.valueOf(color));
        p.setProperty("respawn", String.valueOf(respawn));
        p.setProperty("merge", String.valueOf(merge));
        try (Writer writer = Files.newBufferedWriter(file())) {
            p.store(writer, "Automaton Grinder");
        } catch (IOException e) {
            System.err.println("Automaton Grinder could not save settings: " + e);
        }
    }

    private static boolean bool(Properties p, String key) {
        return Boolean.parseBoolean(p.getProperty(key, "true"));
    }

    private static int number(Properties p, String key, int fallback, int limit) {
        try {
            return Math.floorMod(Integer.parseInt(p.getProperty(key, String.valueOf(fallback))), limit);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
