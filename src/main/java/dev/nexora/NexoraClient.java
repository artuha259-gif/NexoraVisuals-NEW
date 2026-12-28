package dev.nexora;

import dev.nexora.config.Config;
import dev.nexora.gui.ClickGuiScreen;
import dev.nexora.gui.GuiServer;
import dev.nexora.hud.Hud;
import dev.nexora.utilities.AutoSprint;
import dev.nexora.visuals.ShaderSky;
import dev.nexora.visuals.TargetEsp;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class NexoraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        GuiServer gui = new GuiServer();
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.nexora.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.nexora"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new ClickGuiScreen(open, gui::open));
            }
            AutoSprint.tick(mc);
            TargetEsp.tick(mc);
        });
        // Order matters: sky first, then the target effects on top of it.
        WorldRenderEvents.AFTER_ENTITIES.register(ShaderSky::render);
        WorldRenderEvents.AFTER_ENTITIES.register(TargetEsp::render);
        HudRenderCallback.EVENT.register(Hud::render);
    }
}
