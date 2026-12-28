package dev.nexora.utilities;

import dev.nexora.config.Config;
import net.minecraft.client.MinecraftClient;

public final class AutoSprint {
    private static boolean held;

    public static void tick(MinecraftClient mc) {
        if (Config.bool("sprint.on") && mc.player != null) {
            mc.options.sprintKey.setPressed(true);
            held = true;
        } else if (held) {
            mc.options.sprintKey.setPressed(false);
            held = false;
        }
    }
}
