package dev.nexora.hud;

import dev.nexora.animations.Smooth;
import dev.nexora.colors.Colors;
import dev.nexora.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.List;

public final class Hud {
    private static final Smooth SHOW = new Smooth();
    private static final Style BOLD = Style.EMPTY.withFont(Identifier.of("nexora", "inter_semibold"));
    private static final Style REGULAR = Style.EMPTY.withFont(Identifier.of("nexora", "inter"));

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float show = SHOW.to(Config.bool("hud.on") ? 1 : 0, 10);
        if (show < 0.02f || mc.player == null || mc.options.hudHidden) return;

        List<Text> lines = new ArrayList<>();
        if (Config.bool("hud.watermark")) lines.add(Text.literal("NEXORA VISUALS").setStyle(BOLD));
        if (Config.bool("hud.fps")) lines.add(Text.literal(mc.getCurrentFps() + " FPS").setStyle(REGULAR));
        if (Config.bool("hud.coords")) lines.add(Text.literal(String.format("XYZ %d  %d  %d",
                mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ())).setStyle(REGULAR));

        int widest = 0;
        for (Text t : lines) widest = Math.max(widest, mc.textRenderer.getWidth(t) + 14);
        // Position is a percentage of the free screen space, so it fits every resolution.
        int x = (int) ((ctx.getScaledWindowWidth() - widest) * Config.num("hud.x") / 100f);
        int y = (int) ((ctx.getScaledWindowHeight() - lines.size() * 18) * Config.num("hud.y") / 100f);
        x -= (int) ((1 - show) * 20);
        for (int i = 0; i < lines.size(); i++) {
            int top = y + i * 18, w = mc.textRenderer.getWidth(lines.get(i)) + 14;
            int bg = Colors.alpha(0x070B1C, 0.75f * show);
            ctx.fill(x + 1, top, x + w - 1, top + 16, bg);
            ctx.fill(x, top + 1, x + 1, top + 15, bg);
            ctx.fill(x + w - 1, top + 1, x + w, top + 15, bg);
            ctx.fill(x + 3, top + 3, x + 5, top + 13, Colors.alpha(Colors.gradient(i * 0.15f), show));
            ctx.drawText(mc.textRenderer, lines.get(i), x + 9, top + 4, Colors.alpha(0xEEF0FF, Math.max(0.05f, show)), false);
        }
    }
}
