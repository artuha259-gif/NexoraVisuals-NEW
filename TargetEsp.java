package dev.nexora.visuals;

import dev.nexora.animations.Smooth;
import dev.nexora.colors.Colors;
import dev.nexora.config.Config;
import dev.nexora.render.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class TargetEsp {
    private static final Smooth FADE = new Smooth();
    private static LivingEntity target;
    private static boolean looking;

    public static void tick(MinecraftClient mc) {
        looking = false;
        if (mc.world == null || mc.player == null) { target = null; return; }
        if (target != null && (target.isRemoved() || target.getWorld() != mc.world)) target = null;
        if (!Config.bool("esp.on")) return;
        double range = Config.num("esp.range");
        Vec3d from = mc.player.getCameraPosVec(1f);
        Vec3d to = from.add(mc.player.getRotationVec(1f).multiply(range));
        // A wall between the player and a mob hides it.
        HitResult wall = mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getPos();
        var hit = ProjectileUtil.raycast(mc.player, from, to, new Box(from, to).expand(1), TargetEsp::allowed, from.squaredDistanceTo(to));
        if (hit != null) { target = (LivingEntity) hit.getEntity(); looking = true; }
    }

    private static boolean allowed(Entity e) {
        if (!(e instanceof LivingEntity l) || e instanceof ArmorStandEntity || !l.isAlive() || e.isInvisible()) return false;
        if (e instanceof PlayerEntity) return Config.bool("esp.players");
        if (e instanceof PassiveEntity) return Config.bool("esp.animals");
        return Config.bool("esp.mobs");
    }

    public static void render(WorldRenderContext ctx) {
        float fade = FADE.to(looking && Config.bool("esp.on") ? 1 : 0, 9);
        if (target == null || fade < 0.01f) return;
        float delta = ctx.tickCounter().getTickDelta(false);
        Vector3f base = target.getLerpedPos(delta).subtract(ctx.camera().getPos()).toVector3f();
        Vector3f right = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        Vector3f up = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());
        float size = Config.num("esp.size"), w = target.getWidth() * size, h = target.getHeight();
        float a = Config.num("esp.alpha") * fade, power = Config.num("esp.intensity");
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        boolean own = !Config.bool("esp.useClient");
        int fixed = Colors.hex(Config.str("esp.color"));
        String mode = Config.str("esp.mode");
        Matrix4f mat = ctx.matrixStack().peek().getPositionMatrix();
        Draw d = new Draw(mat);

        switch (mode) {
            case "SQUARE" -> {
                Vector3f c = new Vector3f(base).add(0, h / 2, 0);
                float grow = 1 + (1 - fade) * 0.4f + 0.03f * (float) Math.sin(time * 3) * power;
                float hw = w * 0.8f * grow, hh = h * 0.6f * grow, len = Math.min(hw, hh) * 0.5f, t = 0.025f * size;
                for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
                    int col = Colors.alpha(own ? fixed : Colors.gradient(time * 0.3f + sx * 0.2f + sy * 0.1f), a);
                    Vector3f corner = new Vector3f(c).add(new Vector3f(right).mul(sx * hw)).add(new Vector3f(up).mul(sy * hh));
                    bar(d, new Vector3f(corner).sub(new Vector3f(right).mul(sx * len / 2)), right, up, len / 2, t, col);
                    bar(d, new Vector3f(corner).sub(new Vector3f(up).mul(sy * len / 2)), right, up, t, len / 2, col);
                }
            }
            case "SPIRIT" -> {
                for (int s = 0; s < 3; s++) for (int i = 0; i < 24; i++) {
                    float t = time * 2.4f * Math.max(0.2f, power) - i * 0.09f, ang = t + s * 2.094f, tail = 1 - i / 24f;
                    Vector3f p = new Vector3f(base).add((float) Math.cos(ang) * w,
                            h * (0.5f + 0.4f * (float) Math.sin(t * 0.7f + s * 2)), (float) Math.sin(ang) * w);
                    int col = own ? fixed : Colors.gradient(s / 3f + i * 0.01f);
                    d.square(p, right, up, 0.11f * size * tail, Colors.alpha(col, a * tail * 0.35f));
                    d.square(p, right, up, 0.05f * size * tail, Colors.alpha(col, a * tail));
                }
            }
            default -> { // RING: a real circle around the body, its far side hidden by the depth test
                float y = h * (0.5f + 0.38f * (float) Math.sin(time * 2)), r = w * 0.95f;
                float trail = -(float) Math.cos(time * 2) * 0.22f * power;
                for (int i = 0; i < 64; i++) {
                    float a0 = i / 64f * 6.2832f, a1 = (i + 1) / 64f * 6.2832f;
                    int c0 = own ? fixed : Colors.gradient(i / 64f + time * 0.3f);
                    int c1 = own ? fixed : Colors.gradient((i + 1) / 64f + time * 0.3f);
                    Vector3f p0 = new Vector3f(base).add((float) Math.cos(a0) * r, y, (float) Math.sin(a0) * r);
                    Vector3f p1 = new Vector3f(base).add((float) Math.cos(a1) * r, y, (float) Math.sin(a1) * r);
                    d.quad(p0, p1, new Vector3f(p1).add(0, trail, 0), new Vector3f(p0).add(0, trail, 0),
                            Colors.alpha(c0, a * 0.7f), Colors.alpha(c1, a * 0.7f), Colors.alpha(c1, 0), Colors.alpha(c0, 0));
                    d.quad(p0, p1, new Vector3f(p1).add(0, 0.03f, 0), new Vector3f(p0).add(0, 0.03f, 0),
                            Colors.alpha(c0, a), Colors.alpha(c1, a), Colors.alpha(c1, a), Colors.alpha(c0, a));
                }
            }
        }
        d.flush(mode.equals("SPIRIT"));

        if (Config.bool("esp.chest")) {
            // Pulled towards the camera so the body does not hide it.
            Vector3f c = new Vector3f(base).add(0, h * 0.65f, 0);
            float dist = c.length();
            if (dist > 0.1f) c.mul(Math.max(0.1f, dist - target.getWidth() * 0.8f) / dist);
            int col = own ? fixed : Colors.gradient(time * 0.3f);
            Draw mark = new Draw(mat);
            bar(mark, c, right, up, 0.08f * size, 0.08f * size, Colors.alpha(col, a * 0.4f));
            bar(mark, c, right, up, 0.04f * size, 0.04f * size, Colors.alpha(col, a));
            mark.flush(false);
        }
    }

    private static void bar(Draw d, Vector3f c, Vector3f right, Vector3f up, float hw, float hh, int col) {
        Vector3f r = new Vector3f(right).mul(hw), u = new Vector3f(up).mul(hh);
        d.quad(new Vector3f(c).sub(r).sub(u), new Vector3f(c).add(r).sub(u), new Vector3f(c).add(r).add(u), new Vector3f(c).sub(r).add(u), col, col, col, col);
    }
}
