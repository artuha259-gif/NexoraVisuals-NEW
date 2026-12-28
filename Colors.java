package dev.nexora.colors;

import dev.nexora.animations.Smooth;
import dev.nexora.config.Config;

public final class Colors {
    private static final Smooth[] MAIN = {new Smooth(), new Smooth(), new Smooth()};

    public static int hex(String s) {
        try { return Integer.parseInt(s.replace("#", ""), 16) & 0xFFFFFF; }
        catch (NumberFormatException e) { return 0x6C63FF; }
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    public static int alpha(int rgb, float a) {
        return (int) (Math.max(0, Math.min(1, a)) * 255) << 24 | rgb;
    }

    /** ClientColor with a smooth transition after a change. */
    public static int client() {
        int t = hex(Config.str("color.main"));
        return Math.round(MAIN[0].to(t >> 16 & 255, 6)) << 16 | Math.round(MAIN[1].to(t >> 8 & 255, 6)) << 8 | Math.round(MAIN[2].to(t & 255, 6));
    }

    /** Point of the client gradient, phase in turns. */
    public static int gradient(float phase) {
        int main = client();
        if (!Config.bool("color.gradient")) return main;
        return mix(main, hex(Config.str("color.second")), 0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2));
    }
}
