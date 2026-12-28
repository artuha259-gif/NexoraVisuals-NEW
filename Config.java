package dev.nexora.config;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.*;

/** All settings as one flat JSON object. A new setting = one line in the static block. */
public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexora.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final JsonObject DATA = new JsonObject();

    static {
        def("color.main", "#6c63ff"); def("color.second", "#ff5fb0"); def("color.gradient", true);
        def("sky.on", true); def("sky.main", "#7b3fd1"); def("sky.second", "#ff6fae"); def("sky.base", "#0a0f33");
        def("sky.intensity", 1.0); def("sky.brightness", 1.0); def("sky.stars", true); def("sky.aurora", true); def("sky.clouds", true);
        def("esp.on", true); def("esp.mode", "RING"); def("esp.players", true); def("esp.mobs", true); def("esp.animals", true);
        def("esp.chest", true); def("esp.useClient", true); def("esp.color", "#6c63ff");
        def("esp.size", 1.0); def("esp.alpha", 0.9); def("esp.intensity", 1.0); def("esp.range", 24.0);
        def("hud.on", true); def("hud.watermark", true); def("hud.fps", true); def("hud.coords", true);
        def("hud.x", 1.0); def("hud.y", 1.0);
        def("sprint.on", false);
    }

    private static void def(String k, String v) { DATA.addProperty(k, v); }
    private static void def(String k, boolean v) { DATA.addProperty(k, v); }
    private static void def(String k, double v) { DATA.addProperty(k, v); }

    public static synchronized boolean bool(String k) { return DATA.get(k).getAsBoolean(); }
    public static synchronized float num(String k) { return DATA.get(k).getAsFloat(); }
    public static synchronized String str(String k) { return DATA.get(k).getAsString(); }
    public static synchronized String json() { return GSON.toJson(DATA); }

    /** Takes only known keys with a matching type, so a broken file or request cannot crash the game. */
    public static synchronized void merge(String json) {
        JsonObject in = JsonParser.parseString(json).getAsJsonObject();
        for (var e : in.entrySet()) {
            JsonElement old = DATA.get(e.getKey());
            if (old == null || !e.getValue().isJsonPrimitive()) continue;
            JsonPrimitive a = old.getAsJsonPrimitive(), b = e.getValue().getAsJsonPrimitive();
            if (a.isBoolean() == b.isBoolean() && a.isNumber() == b.isNumber()) DATA.add(e.getKey(), b);
        }
    }

    public static void load() {
        try { if (Files.exists(FILE)) merge(Files.readString(FILE)); }
        catch (Exception e) { System.err.println("[NEXORA] bad config: " + e); }
    }

    public static synchronized void save() {
        try { Files.writeString(FILE, json()); }
        catch (IOException e) { System.err.println("[NEXORA] cannot save: " + e); }
    }
}
