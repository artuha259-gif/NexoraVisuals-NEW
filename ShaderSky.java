package dev.nexora.visuals;

import dev.nexora.colors.Colors;
import dev.nexora.config.Config;
import dev.nexora.render.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;
import org.joml.Vector3f;
import java.util.Random;

/**
 * A dome drawn in the world behind the terrain: it is depth tested and lies beyond
 * the render distance, so blocks and mobs cover it like a real sky.
 */
public final class ShaderSky {
    private static final int SEG = 96, RINGS = 40;
    private static final Vector3f[][] DIR = new Vector3f[RINGS + 1][SEG + 1];
    private static final Vector3f[] STARS = new Vector3f[600];

    static {
        for (int i = 0; i <= RINGS; i++) {
            double el = Math.toRadians(-90 + 180.0 * i / RINGS);
            for (int j = 0; j <= SEG; j++) {
                double az = Math.PI * 2 * j / SEG;
                DIR[i][j] = new Vector3f((float) (Math.cos(el) * Math.cos(az)), (float) Math.sin(el), (float) (Math.cos(el) * Math.sin(az)));
            }
        }
        Random r = new Random(7);
        for (int i = 0; i < STARS.length; i++) {
            float y = 0.08f + r.nextFloat() * 0.92f, h = (float) Math.sqrt(1 - y * y), a = r.nextFloat() * 6.2832f;
            STARS[i] = new Vector3f(h * (float) Math.cos(a), y, h * (float) Math.sin(a));
        }
    }

    public static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.bool("sky.on") || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
        float radius = mc.options.getClampedViewDistance() * 16 * 2.5f;
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        float k = Config.num("sky.intensity"), light = Config.num("sky.brightness");
        int base = Colors.hex(Config.str("sky.base")), main = Colors.hex(Config.str("sky.main")), pink = Colors.hex(Config.str("sky.second"));
        boolean clouds = Config.bool("sky.clouds"), aurora = Config.bool("sky.aurora");
        var mat = ctx.matrixStack().peek().getPositionMatrix();

        int[][] col = new int[RINGS + 1][SEG + 1];
        for (int i = 0; i <= RINGS; i++) for (int j = 0; j <= SEG; j++) {
            Vector3f d = DIR[i][j];
            float h = Math.max(0, d.y);
            int c = Colors.mix(pink, main, h / 0.3f);
            c = Colors.mix(c, base, (h - 0.22f) / 0.5f);
            if (clouds) {
                float n = noise(d.x * 3 + time * 0.02f, d.y * 9, d.z * 3) * 0.65f + noise(d.x * 8, d.y * 20, d.z * 8 + time * 0.04f) * 0.35f;
                float cover = Math.max(0, n - 0.45f) * 3f * Math.max(0, 1 - h * 1.5f);
                c = Colors.mix(c, Colors.mix(pink, main, h * 3.5f), cover * k);
            }
            if (aurora) {
                float wave = 0.45f + 0.12f * (float) Math.sin(d.x * 4 + time * 0.25f) + 0.07f * (float) Math.sin(d.z * 7 - time * 0.4f);
                float band = Math.max(0, 1 - Math.abs(d.y - wave) / 0.16f);
                float rays = noise(d.x * 14 + time * 0.15f, 0, d.z * 14);
                c = Colors.mix(c, 0x3DF5C0, band * band * rays * 0.8f * k);
            }
            col[i][j] = Colors.alpha(scale(c, light), Math.min(1, k));
        }

        Draw dome = new Draw(mat);
        for (int i = 0; i < RINGS; i++) for (int j = 0; j < SEG; j++)
            dome.quad(at(i, j, radius), at(i + 1, j, radius), at(i + 1, j + 1, radius), at(i, j + 1, radius),
                    col[i][j], col[i + 1][j], col[i + 1][j + 1], col[i][j + 1]);
        dome.flush(false);

        if (!Config.bool("sky.stars")) return;
        Draw stars = new Draw(mat);
        for (int i = 0; i < STARS.length; i++) {
            Vector3f d = STARS[i];
            Vector3f right = new Vector3f(d).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(d);
            float twinkle = 0.55f + 0.45f * (float) Math.sin(time * (1 + i % 5 * 0.4f) + i);
            stars.square(new Vector3f(d).mul(radius * 0.98f), right, up, radius * (i % 17 == 0 ? 0.0032f : 0.0014f),
                    Colors.alpha(0xEAF0FF, twinkle * Math.min(1, light) * Math.min(1, k)));
        }
        stars.flush(true);
    }

    private static Vector3f at(int i, int j, float r) { return new Vector3f(DIR[i][j]).mul(r); }

    private static int scale(int c, float f) {
        return Math.min(255, (int) ((c >> 16 & 255) * f)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * f)) << 8 | Math.min(255, (int) ((c & 255) * f));
    }

    private static float hash(int x, int y, int z) {
        int n = x * 374761393 + y * 668265263 + z * 1274126177;
        n = (n ^ (n >>> 13)) * 1103515245;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535f;
    }

    /** Smooth 3D value noise; 3D so there is no seam around the horizon. */
    private static float noise(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
        float v = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            v += hash(ix + a, iy + b, iz + c) * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz);
        }
        return v;
    }
}
