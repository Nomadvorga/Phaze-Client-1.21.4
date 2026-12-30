package vorga.phazeclient.api.system.shape.implement;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import vorga.phazeclient.api.system.hud.Render2DState;
import vorga.phazeclient.api.system.hud.Render2DBuffers;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import vorga.phazeclient.api.system.draw.DrawEngineImpl;
import vorga.phazeclient.api.system.draw.PhazeAlpha;
import vorga.phazeclient.api.system.shape.Shape;
import vorga.phazeclient.api.system.shape.ShapeProperties;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.base.util.color.ColorUtil;

/** Source HUD mask: one-pixel coverage and an inset stroke, shared by fill and border. */
public final class SolidPanel implements Shape {
    private static final ShaderProgramKey SHADER = new ShaderProgramKey(
            Identifier.of("phaze", "core/solid_panel"), VertexFormats.POSITION, Defines.EMPTY);
    private final DrawEngineImpl engine = new DrawEngineImpl();
    @Override public void render(ShapeProperties shape) {
        if (BatchedRectangle.isBatching()) {
            BatchedRectangle.submitPanel(shape);
            return;
        }
        var client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return;
        GuiBatch.flush();
        Matrix4f matrix = shape.getMatrix().peek().getPositionMatrix();
        float scale = (float) client.getWindow().getScaleFactor();
        float sx = scale * (float) Math.hypot(matrix.m00(), matrix.m01());
        float sy = scale * (float) Math.hypot(matrix.m10(), matrix.m11());
        if (!(sx > 0 && sy > 0)) return;
        float width = shape.getWidth() * sx, height = shape.getHeight() * sy;
        float px = 0.5F / sx, py = 0.5F / sy;
        Vector4f radius = new Vector4f(shape.getRound()).mul(sy);
        int fill = PhazeAlpha.tint(shape.getColor().x), border = PhazeAlpha.tint(shape.getOutlineColor());
        try (Render2DState state = Render2DState.join()) {
            RenderSystem.enableBlend();
            vorga.phazeclient.api.system.hud.HudCapture.guiBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            var shader = RenderSystem.setShader(SHADER);
            if (shader == null) throw new IllegalStateException("HUD solid panel shader is unavailable");
            shader.getUniformOrDefault("PanelFill").set(ColorUtil.redf(fill), ColorUtil.greenf(fill), ColorUtil.bluef(fill), ColorUtil.alphaf(fill));
            shader.getUniformOrDefault("PanelBorder").set(ColorUtil.redf(border), ColorUtil.greenf(border), ColorUtil.bluef(border), ColorUtil.alphaf(border));
            shader.getUniformOrDefault("Radius").set(radius);
            shader.getUniformOrDefault("Size").set(width, height);
            shader.getUniformOrDefault("BorderThickness").set(shape.getThickness() * sy);
            var vertices = Render2DBuffers.begin(VertexFormats.POSITION);
            try {
                engine.quad(matrix, vertices, shape.getX() - px, shape.getY() - py,
                        shape.getWidth() + px * 2, shape.getHeight() + py * 2);
                BufferRenderer.drawWithGlobalProgram(vertices.end());
            } catch (RuntimeException | Error failure) {
                Render2DBuffers.discardImmediate();
                throw failure;
            }
        }
    }
}
