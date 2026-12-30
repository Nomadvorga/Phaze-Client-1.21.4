package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.MemoryStack;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;

/** Native 1.21.4 submission for HUD geometry extracted by the shared HUD engine. */
public final class HudGui {
    public static final VertexFormat MASK_FORMAT = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR)
            .add("UV0", VertexFormatElement.UV_0).add("UV1", VertexFormatElement.UV_1)
            .add("UV2", VertexFormatElement.UV_2).build();
    public static final ShaderProgramKey GUI = ShaderProgramKeys.POSITION_COLOR;
    public static final ShaderProgramKey KEY_MASK = shader("key_mask");
    public static final ShaderProgramKey MINIMAP = shader("minimap");
    public static final ShaderProgramKey MINIMAP_SYMBOL = shader("minimap_symbol");
    private HudGui() { }

    private static ShaderProgramKey shader(String name) {
        return new ShaderProgramKey(Identifier.of("phaze", "core/" + name), MASK_FORMAT, Defines.EMPTY);
    }

    public record Texture(Identifier id) {
        public static Texture empty() { return new Texture(null); }
    }

    public interface Element {
        ShaderProgramKey pipeline();
        Texture textureSetup();
        ScreenRect scissorArea();
        ScreenRect bounds();
        void setupVertices(VertexConsumer vertices);
    }

    public static org.joml.Matrix4f matrix4(Matrix3x2fc p) {
        return new org.joml.Matrix4f().m00(p.m00()).m01(p.m01()).m10(p.m10()).m11(p.m11())
                .m30(p.m20()).m31(p.m21());
    }

    public static Matrix3x2f pose(DrawContext context) {
        var m = context.getMatrices().peek().getPositionMatrix();
        return new Matrix3x2f(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31());
    }

    public static ScreenRect clip(DrawContext context) {
        if (!GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST)) return null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var box = stack.mallocInt(4);
            GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX, box);
            var window = MinecraftClient.getInstance().getWindow();
            double scale = window.getScaleFactor();
            int left = (int) Math.floor(box.get(0) / scale);
            int top = (int) Math.floor((window.getFramebufferHeight() - box.get(1) - box.get(3)) / scale);
            return new ScreenRect(left, top, (int) Math.ceil(box.get(2) / scale), (int) Math.ceil(box.get(3) / scale));
        }
    }

    public static VertexConsumer vertex(VertexConsumer out, Matrix3x2fc pose, float x, float y) {
        return out.vertex(pose.m00() * x + pose.m10() * y + pose.m20(),
                pose.m01() * x + pose.m11() * y + pose.m21(), 0);
    }

    public static void submit(DrawContext context, Element element) {
        if (element.bounds() == null) return;
        context.draw();
        BatchedRectangle.flushIfBatching();
        try (Render2DState state = Render2DState.capture()) {
            RenderSystem.enableBlend();
            HudCapture.guiBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            var shader = RenderSystem.setShader(element.pipeline());
            if (shader == null) throw new IllegalStateException("Missing HUD shader " + element.pipeline().configId());
            if (element.textureSetup().id() != null) RenderSystem.setShaderTexture(0, element.textureSetup().id());
            BufferBuilder builder = Render2DBuffers.begin(element.pipeline().vertexFormat());
            try {
                element.setupVertices(builder);
                try (BuiltBuffer built = builder.end()) { BufferRenderer.drawWithGlobalProgram(built); }
            } catch (RuntimeException | Error failure) {
                Render2DBuffers.discardImmediate();
                throw failure;
            }
        }
    }
}
