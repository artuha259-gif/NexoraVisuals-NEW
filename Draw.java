package dev.nexora.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A batch of coloured quads in camera-relative world space. */
public final class Draw {
    private final BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
    private final Matrix4f m;

    public Draw(Matrix4f m) { this.m = m; }

    private void vertex(Vector3f p, int argb) { buf.vertex(m, p.x, p.y, p.z).color(argb); }

    public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int c1, int c2, int c3, int c4) {
        vertex(a, c1); vertex(b, c2); vertex(c, c3); vertex(d, c4);
    }

    /** Small flat square facing the viewer, spanned by the given right/up axes. */
    public void square(Vector3f p, Vector3f right, Vector3f up, float s, int argb) {
        Vector3f r = new Vector3f(right).mul(s), u = new Vector3f(up).mul(s);
        quad(new Vector3f(p).sub(r), new Vector3f(p).add(u), new Vector3f(p).add(r), new Vector3f(p).sub(u), argb, argb, argb, argb);
    }

    public void flush(boolean additive) {
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableDepthTest();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BuiltBuffer built = buf.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
