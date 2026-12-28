package dev.nexora.gui;

import com.google.gson.JsonObject;
import dev.nexora.animations.Smooth;
import dev.nexora.colors.Colors;
import dev.nexora.config.Config;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** In-game Click GUI with the same layout as the web page. Drawn in a fixed 480x360 space and scaled. */
public final class ClickGuiScreen extends Screen {
    private static final int W = 480, H = 360, NAV = 106, PANEL = 279, TOP = 14, BOTTOM = 350;
    private static final Style BOLD = Style.EMPTY.withFont(Identifier.of("nexora", "inter_semibold"));
    private static final Style REGULAR = Style.EMPTY.withFont(Identifier.of("nexora", "inter"));

    private enum Kind { BOOL, RANGE, MODE, COLOR }
    private record Setting(String key, String label, Kind kind, float min, float max, float step) {}
    private record Preset(String[] colors) {}
    private record Feature(String tab, String name, String desc, String on, String[] keys, Preset[] presets, Setting[] settings) {}
    private record Hit(int x, int y, int w, int h, boolean drag, Consumer<Float> action) {}

    private static Setting b(String k, String l) { return new Setting(k, l, Kind.BOOL, 0, 0, 0); }
    private static Setting c(String k, String l) { return new Setting(k, l, Kind.COLOR, 0, 0, 0); }
    private static Setting r(String k, String l, float min, float max, float step) { return new Setting(k, l, Kind.RANGE, min, max, step); }
    private static Preset p(String... colors) { return new Preset(colors); }

    private static final Feature[] FEATURES = {
        new Feature("HUD", "Интерфейс HUD", "Название, FPS, координаты", "hud.on", null, null, new Setting[]{
            b("hud.watermark", "Название"), b("hud.fps", "FPS"), b("hud.coords", "Координаты"),
            r("hud.x", "По горизонтали, %", 0, 100, 1), r("hud.y", "По вертикали, %", 0, 100, 1)}),
        new Feature("VISUALS", "ShaderSky", "Небо с облаками, звёздами и сиянием", "sky.on",
            new String[]{"sky.main", "sky.second", "sky.base"},
            new Preset[]{p("#7b3fd1", "#ff6fae", "#0a0f33"), p("#1f7a9e", "#8af0d0", "#030c20"), p("#a03a7a", "#ff9a5c", "#1a1040"), p("#27307a", "#6a4fb0", "#02030f")},
            new Setting[]{c("sky.main", "Основной цвет"), c("sky.second", "Горизонт"), c("sky.base", "Зенит"),
                r("sky.intensity", "Интенсивность", 0, 1.5f, 0.05f), r("sky.brightness", "Яркость", 0.3f, 1.6f, 0.05f),
                b("sky.stars", "Звёзды"), b("sky.clouds", "Облака"), b("sky.aurora", "Северное сияние")}),
        new Feature("VISUALS", "ClientColor", "Цвет меню, HUD и TargetESP", null,
            new String[]{"color.main", "color.second"},
            new Preset[]{p("#6c63ff", "#ff5fb0"), p("#38bdf8", "#818cf8"), p("#2dd4bf", "#a3e635"), p("#ff5a5f", "#ffb347")},
            new Setting[]{c("color.main", "Основной цвет"), c("color.second", "Второй цвет"), b("color.gradient", "Градиент")}),
        new Feature("VISUALS", "TargetESP", "Подсветка существа под прицелом", "esp.on", null, null, new Setting[]{
            new Setting("esp.mode", "Режим", Kind.MODE, 0, 0, 0), b("esp.players", "Игроки"), b("esp.mobs", "Мобы"),
            b("esp.animals", "Животные"), b("esp.chest", "Индикатор на груди"), b("esp.useClient", "Использовать ClientColor"),
            c("esp.color", "Свой цвет"), r("esp.size", "Размер", 0.5f, 2, 0.05f), r("esp.alpha", "Непрозрачность", 0.1f, 1, 0.05f),
            r("esp.intensity", "Интенсивность", 0, 2, 0.05f), r("esp.range", "Дальность", 4, 64, 1)}),
        new Feature("UTILITIES", "AutoSprint", "Постоянный бег при движении вперёд", "sprint.on", null, null, new Setting[0]),
    };

    // Remembered between openings, like the web page kept its state.
    private static String tab = "VISUALS";
    private static Feature current = FEATURES[1];

    private final KeyBinding openKey;
    private final Runnable openWeb;
    private final Smooth show = new Smooth();
    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private String search = "", hexKey, hexText = "";
    private boolean searching;
    private int scroll;
    private float scale = 1, left, top;

    public ClickGuiScreen(KeyBinding openKey, Runnable openWeb) {
        super(Text.literal("NEXORA VISUALS"));
        this.openKey = openKey;
        this.openWeb = openWeb;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() { Config.save(); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float open = show.to(1, 14);
        scale = Math.min(width / 500f, height / 375f) * (0.94f + 0.06f * open);
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        hits.clear();
        ctx.fill(0, 0, width, height, 0x90000000);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(left, top, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        box(ctx, 0, 0, W, H, 0xF0090D20);
        box(ctx, 0, 0, NAV, H, 0x50000000);
        ctx.fill(PANEL, 1, PANEL + 1, H - 1, 0x18FFFFFF);
        drawNav(ctx);
        drawCards(ctx);
        drawPanel(ctx);
        ctx.getMatrices().pop();
    }

    private void drawNav(DrawContext ctx) {
        text(ctx, "NEXORA", 12, 14, 0xFFEEF0FF, BOLD);
        text(ctx, "VISUALS", 12, 26, 0xFFEEF0FF, BOLD);
        String[] tabs = {"HUD", "VISUALS", "UTILITIES"};
        for (int i = 0; i < tabs.length; i++) {
            String t = tabs[i];
            button(ctx, 10, 52 + i * 28, NAV - 20, t, t.equals(tab), () -> {
                tab = t;
                search = "";
                for (Feature f : FEATURES) if (f.tab.equals(t)) { select(f); break; }
            });
        }
        button(ctx, 10, H - 32, NAV - 20, "В браузере", false, openWeb);
    }

    private void drawCards(DrawContext ctx) {
        int x = NAV + 10, w = PANEL - NAV - 20;
        box(ctx, x, TOP, w, 22, 0xFF141A38);
        String hint = search.isEmpty() && !searching ? "Поиск функций" : search + (searching ? "_" : "");
        text(ctx, hint, x + 8, TOP + 7, 0xFF98A0C4, REGULAR);
        hits.add(new Hit(x, TOP, w, 22, false, v -> searching = true));

        String q = search.toLowerCase();
        int y = TOP + 32;
        for (Feature f : FEATURES) {
            if (q.isEmpty() ? !f.tab.equals(tab) : !(f.name + f.desc).toLowerCase().contains(q)) continue;
            var desc = textRenderer.wrapLines(Text.literal(f.desc).setStyle(REGULAR), w - 48);
            int h = 24 + desc.size() * 10;
            if (f == current) box(ctx, x - 1, y - 1, w + 2, h + 2, accent());
            box(ctx, x, y, w, h, 0xFF10152F);
            text(ctx, f.name, x + 8, y + 7, 0xFFEEF0FF, BOLD);
            for (int i = 0; i < desc.size(); i++) ctx.drawText(textRenderer, desc.get(i), x + 8, y + 19 + i * 10, 0xFF98A0C4, false);
            hits.add(new Hit(x, y, w, h, false, v -> select(f)));
            if (f.on != null) toggle(ctx, x + w - 36, y + h / 2 - 7, f.on);
            y += h + 6;
        }
    }

    private void drawPanel(DrawContext ctx) {
        int x = PANEL + 10, w = W - PANEL - 20, y = TOP;
        text(ctx, current.name, x, y, 0xFFEEF0FF, BOLD);
        y += 13;
        for (var line : textRenderer.wrapLines(Text.literal(current.desc).setStyle(REGULAR), w)) {
            ctx.drawText(textRenderer, line, x, y, 0xFF98A0C4, false);
            y += 10;
        }
        y += 6;
        if (current.presets != null) {
            for (int i = 0; i < current.presets.length; i++) {
                String[] colors = current.presets[i].colors;
                int dx = x + i * 24;
                ctx.fillGradient(dx, y, dx + 18, y + 18, 0xFF000000 | Colors.hex(colors[0]), 0xFF000000 | Colors.hex(colors[1]));
                String[] keys = current.keys;
                hits.add(new Hit(dx, y, 18, 18, false, v -> {
                    for (int k = 0; k < keys.length; k++) set(keys[k], colors[k]);
                    hexKey = null;
                }));
            }
            y += 26;
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, current.settings.length - 1)));
        for (int i = scroll; i < current.settings.length; i++) {
            Setting s = current.settings[i];
            int h = s.kind == Kind.COLOR ? 62 : s.kind == Kind.RANGE ? 30 : 24;
            if (y + h > BOTTOM) {
                text(ctx, "▼ колесо мыши", x, BOTTOM, 0xFF98A0C4, REGULAR);
                break;
            }
            draw(ctx, s, x, y, w);
            ctx.fill(x, y + h - 1, x + w, y + h, 0x10FFFFFF);
            y += h;
        }
    }

    private void draw(DrawContext ctx, Setting s, int x, int y, int w) {
        switch (s.kind) {
            case BOOL -> {
                text(ctx, s.label, x, y + 7, 0xFFEEF0FF, REGULAR);
                toggle(ctx, x + w - 28, y + 4, s.key);
            }
            case MODE -> {
                text(ctx, s.label, x, y + 7, 0xFFEEF0FF, REGULAR);
                String mode = Config.str(s.key);
                button(ctx, x + w - 70, y + 1, 70, mode, false, () ->
                        set(s.key, mode.equals("SQUARE") ? "SPIRIT" : mode.equals("SPIRIT") ? "RING" : "SQUARE"));
            }
            case RANGE -> {
                float value = Config.num(s.key);
                String shown = s.step >= 1 ? String.valueOf(Math.round(value)) : String.valueOf(Math.round(value * 100) / 100f);
                text(ctx, s.label + ": " + shown, x, y + 4, 0xFFEEF0FF, REGULAR);
                slider(ctx, x, y + 18, w, (value - s.min) / (s.max - s.min), accent(), t -> {
                    double v = s.min + Math.round(t * (s.max - s.min) / s.step) * (double) s.step;
                    set(s.key, Math.round(v * 100) / 100.0);
                });
            }
            case COLOR -> {
                int rgb = Colors.hex(Config.str(s.key));
                text(ctx, s.label, x, y + 6, 0xFFEEF0FF, REGULAR);
                box(ctx, x + w - 82, y + 2, 16, 16, 0xFF000000 | rgb);
                box(ctx, x + w - 62, y + 1, 62, 18, 0xFF141A38);
                boolean editing = s.key.equals(hexKey);
                text(ctx, editing ? hexText + "_" : Config.str(s.key), x + w - 57, y + 6, 0xFFEEF0FF, REGULAR);
                hits.add(new Hit(x + w - 62, y + 1, 62, 18, false, v -> { hexKey = s.key; hexText = "#"; }));
                for (int i = 0; i < 3; i++) {
                    int shift = 16 - i * 8, part = rgb >> shift & 255, row = y + 26 + i * 12;
                    text(ctx, "RGB".substring(i, i + 1) + " " + part, x, row - 4, 0xFF98A0C4, REGULAR);
                    slider(ctx, x + 36, row, w - 36, part / 255f, 0xFF000000 | 255 << shift, t -> {
                        int next = rgb & ~(255 << shift) | Math.round(t * 255) << shift;
                        set(s.key, String.format("#%06x", next));
                    });
                }
            }
        }
    }

    private void toggle(DrawContext ctx, int x, int y, String key) {
        boolean on = Config.bool(key);
        box(ctx, x, y, 28, 14, on ? accent() : 0xFF2A3050);
        box(ctx, x + (on ? 16 : 2), y + 2, 10, 10, 0xFFFFFFFF);
        hits.add(new Hit(x, y, 28, 14, false, v -> set(key, !on)));
    }

    private void slider(DrawContext ctx, int x, int y, int w, float t, int color, Consumer<Float> change) {
        t = Math.max(0, Math.min(1, t));
        ctx.fill(x, y, x + w, y + 3, 0xFF2A3050);
        ctx.fill(x, y, x + (int) (w * t), y + 3, color);
        box(ctx, x + (int) ((w - 6) * t), y - 2, 6, 7, 0xFFFFFFFF);
        hits.add(new Hit(x, y - 4, w, 11, true, change));
    }

    private void button(DrawContext ctx, int x, int y, int w, String label, boolean active, Runnable click) {
        box(ctx, x, y, w, 22, active ? accent() : 0xFF141A38);
        text(ctx, label, x + 8, y + 7, 0xFFEEF0FF, REGULAR);
        hits.add(new Hit(x, y, w, 22, false, v -> click.run()));
    }

    private void text(DrawContext ctx, String s, int x, int y, int color, Style style) {
        ctx.drawText(textRenderer, Text.literal(s).setStyle(style), x, y, color, false);
    }

    /** Filled rectangle with cut corners. */
    private static void box(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 2, y, x + w - 2, y + 1, color);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        ctx.fill(x, y + 2, x + w, y + h - 2, color);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    private static int accent() { return 0xFF000000 | Colors.client(); }

    private void select(Feature f) {
        current = f;
        scroll = 0;
        hexKey = null;
    }

    private static void set(String key, Object value) {
        JsonObject o = new JsonObject();
        if (value instanceof Boolean v) o.addProperty(key, v);
        else if (value instanceof Number v) o.addProperty(key, v);
        else o.addProperty(key, value.toString());
        Config.merge(o.toString());
    }

    private float localX(double mouseX) { return (float) ((mouseX - left) / scale); }
    private float localY(double mouseY) { return (float) ((mouseY - top) / scale); }

    private void apply(Hit h, double mouseX) {
        h.action.accept(Math.max(0, Math.min(1, (localX(mouseX) - h.x) / h.w)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        float x = localX(mouseX), y = localY(mouseY);
        searching = false;
        hexKey = null;
        // Last drawn wins: a switch lies on top of its card.
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) {
                if (h.drag) dragging = h;
                apply(h, mouseX);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging == null) return false;
        // The colour sliders capture the value they were drawn with, so use the redrawn one.
        for (Hit h : hits) if (h.drag && h.x == dragging.x && h.y == dragging.y) { apply(h, mouseX); break; }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = searching || hexKey != null;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || (!typing && openKey.matchesKey(keyCode, scanCode))) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (searching && !search.isEmpty()) search = search.substring(0, search.length() - 1);
            else if (hexKey != null && hexText.length() > 1) hexText = hexText.substring(0, hexText.length() - 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searching && search.length() < 24) search += chr;
        else if (hexKey != null && Character.digit(chr, 16) >= 0 && hexText.length() < 7) {
            hexText += chr;
            if (hexText.length() == 7) { set(hexKey, hexText.toLowerCase()); hexKey = null; }
        } else return false;
        return true;
    }
}
