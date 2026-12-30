package vorga.phazeclient.base.util.render;

import com.mojang.blaze3d.systems.RenderSystem;
import lombok.NonNull;
import lombok.experimental.UtilityClass;
import vorga.phazeclient.api.system.shape.ShapeProperties;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.implement.Blur;
import vorga.phazeclient.base.QuickImports;
import vorga.phazeclient.base.util.color.ColorUtil;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix3x2fc;
import org.lwjgl.opengl.GL40C;

import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class Render2DUtil implements QuickImports {
    private final List<Quad> QUAD = new ArrayList<>();

    public void onRender(DrawContext context) {
        MatrixStack matrix = context.getMatrices();
        Matrix4f matrix4f = matrix.peek().getPositionMatrix();
        if (!QUAD.isEmpty()) {
            BatchedRectangle.flushIfBatching();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            QUAD.forEach(quad -> drawEngine.quad(matrix4f, buffer, quad.x, quad.y, quad.width, quad.height, quad.color));
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            RenderSystem.disableBlend();
            QUAD.clear();
        }
    }

    public void defaultDrawStack(@NonNull DrawContext context, @NonNull ItemStack stack, float x, float y, boolean rect, boolean drawItemInSlot, float scale) {
        MatrixStack matrix = context.getMatrices();
        if (rect) Blur.INSTANCE.render(ShapeProperties.create(matrix, x, y, 16 * scale + 2, 16 * scale + 2)
                .round(2).color(ColorUtil.HALF_BLACK).build());
        matrix.push();
        matrix.translate(x + 1, y + 1, 0);
        matrix.scale(scale, scale, 1);
        context.drawItem(stack, 0, 0);
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (drawItemInSlot && client != null) context.drawStackOverlay(client.textRenderer, stack, 0, 0);
        matrix.pop();
    }

    public void drawTexture(@NonNull DrawContext context, Identifier id, float x, float y, float size, float round, int uvSize, int regionSize, int textureSize, int backgroundColor) {
        drawTexture(context, id, x, y, size, round, uvSize, regionSize, textureSize, backgroundColor, -1);
    }

    public void drawTexture(@NonNull DrawContext context, Identifier id, float x, float y, float size, float round, int uvSize, int regionSize, int textureSize, int backgroundColor, int color) {
        MatrixStack matrix = context.getMatrices();
        rectangle.render(ShapeProperties.create(matrix, x, y, size, size).round(round).color(backgroundColor).build());

        if (id != null) {
            float uvMin = (float) uvSize / textureSize;
            float uvMax = (uvSize + (float) regionSize) / textureSize;
            drawRoundedTexturedQuad(matrix, id, x, y, size, size, y, y + size, round,
                    uvMin, uvMax, uvMin, uvMax, color);
        }
    }

    public void drawHead(@NonNull DrawContext context, Identifier id, float x, float y, float size, float round, int backgroundColor, int color) {
        drawHead(context, id, x, y, size, round, backgroundColor, color, true);
    }

    public void drawHead(@NonNull DrawContext context, Identifier id, float x, float y, float size,
                         float round, int backgroundColor, int color, boolean overlay) {
        MatrixStack matrix = context.getMatrices();
        rectangle.render(ShapeProperties.create(matrix, x, y, size, size).round(round).color(backgroundColor).build());

        if (id != null) {
            int drawX = Math.round(x);
            int drawY = Math.round(y);
            int drawSize = Math.max(1, Math.round(size));
            context.drawTexture(RenderLayer::getGuiTextured, id, drawX, drawY,
                    8.0F, 8.0F, drawSize, drawSize, 8, 8, 64, 64, color);
            if (overlay) {
                context.drawTexture(RenderLayer::getGuiTextured, id, drawX, drawY,
                        40.0F, 8.0F, drawSize, drawSize, 8, 8, 64, 64, color);
            }
        }
    }

    public void drawSprite(@NonNull MatrixStack matrix, @NonNull Sprite sprite, float x, float y, float width, int height) {
        drawSprite(matrix, sprite, x, y, width, height, -1);
    }

    public void drawSprite(@NonNull MatrixStack matrix, @NonNull Sprite sprite, float x, float y, float width, int height, int color) {
        if (width != 0 && height != 0) {
            drawTexturedQuad(matrix, sprite.getAtlasId(), x, x + width, y, y + height, sprite.getMinU(), sprite.getMaxU(), sprite.getMinV(), sprite.getMaxV(), color);
        }
    }

    public void drawTexture(@NonNull MatrixStack matrix, @NonNull Identifier texture, int x, int y, float width, float height, float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
        drawTexture(matrix, texture, x, x + width, y, y + height, 0, regionWidth, regionHeight, u, v, textureWidth, textureHeight, color);
    }

    public void drawTexture(@NonNull MatrixStack matrix, @NonNull Identifier texture, float x1, float x2, float y1, float y2, float z, int regionWidth, int regionHeight, float u, float v, int textureWidth, int textureHeight, int color) {
        drawTexturedQuad(matrix, texture, x1, x2, y1, y2, (u + 0.0F) / (float) textureWidth, (u + (float) regionWidth) / (float) textureWidth, (v + 0.0F) / (float) textureHeight, (v + (float) regionHeight) / (float) textureHeight, color);
    }

    public void drawTexturedQuad(@NonNull MatrixStack matrix, @NonNull Identifier texture, float x1, float x2, float y1, float y2, float u1, float u2, float v1, float v2, int color) {
        BatchedRectangle.flushIfBatching();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        Matrix4f matrix4f = matrix.peek().getPositionMatrix();
        buffer.vertex(matrix4f, x1, y1, 0).texture(u1, v1).color(color);
        buffer.vertex(matrix4f, x1, y2, 0).texture(u1, v2).color(color);
        buffer.vertex(matrix4f, x2, y2, 0).texture(u2, v2).color(color);
        buffer.vertex(matrix4f, x2, y1, 0).texture(u2, v1).color(color);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    public void drawQuad(float x, float y, float width, float height, int color) {
        QUAD.add(new Quad(x, y, width, height, ColorUtil.multAlpha(color, RenderSystem.getShaderColor()[3])));
    }

    public record Quad(float x, float y, float width, float height, int color) {
    }

    public void drawRoundedTexturedQuad(
            @NonNull Matrix3x2fc matrix,
            @NonNull Identifier texture,
            float x,
            float y,
            float width,
            float height,
            float clipTop,
            float clipBottom,
            float radius,
            float u1,
            float u2,
            float v1,
            float v2,
            int color
    ) {
        float visibleTop = Math.max(y, clipTop);
        float visibleBottom = Math.min(y + height, clipBottom);
        if (width <= 0.0F || height <= 0.0F || visibleBottom <= visibleTop) {
            return;
        }

        BatchedRectangle.flushIfBatching();
        float safeRadius = Math.min(Math.max(0.0F, radius), Math.min(width, height) * 0.5F);
        int cornerSteps = 10;
        List<Float> bands = new ArrayList<>();
        bands.add(visibleTop);
        bands.add(visibleBottom);
        if (safeRadius > 0.0F) {
            for (int i = 0; i <= cornerSteps; i++) {
                float offset = safeRadius * i / cornerSteps;
                float topBand = y + offset;
                float bottomBand = y + height - safeRadius + offset;
                if (topBand > visibleTop && topBand < visibleBottom) bands.add(topBand);
                if (bottomBand > visibleTop && bottomBand < visibleBottom) bands.add(bottomBand);
            }
        }
        bands.sort(Float::compare);

        try (var saved = vorga.phazeclient.api.system.hud.Render2DState.join()) {
        RenderSystem.enableBlend();
        vorga.phazeclient.api.system.hud.HudCapture.guiBlendFunc();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        Matrix4f matrix4f = GuiMatrix.mat4(matrix);
        for (int i = 0; i + 1 < bands.size(); i++) {
            float bandTop = bands.get(i);
            float bandBottom = bands.get(i + 1);
            if (bandBottom - bandTop <= 0.0001F) continue;

            float topInset = roundedInset(bandTop - y, height, safeRadius);
            float bottomInset = roundedInset(bandBottom - y, height, safeRadius);
            float topV = v1 + (v2 - v1) * ((bandTop - y) / height);
            float bottomV = v1 + (v2 - v1) * ((bandBottom - y) / height);
            float topLeftU = u1 + (u2 - u1) * (topInset / width);
            float topRightU = u2 - (u2 - u1) * (topInset / width);
            float bottomLeftU = u1 + (u2 - u1) * (bottomInset / width);
            float bottomRightU = u2 - (u2 - u1) * (bottomInset / width);

            buffer.vertex(matrix4f,x+topInset,bandTop,0).texture(topLeftU,topV).color(color);
            buffer.vertex(matrix4f,x+bottomInset,bandBottom,0).texture(bottomLeftU,bottomV).color(color);
            buffer.vertex(matrix4f,x+width-bottomInset,bandBottom,0).texture(bottomRightU,bottomV).color(color);
            buffer.vertex(matrix4f,x+width-topInset,bandTop,0).texture(topRightU,topV).color(color);

        }
        BuiltBuffer mesh = buffer.endNullable();
        if (mesh != null) BufferRenderer.drawWithGlobalProgram(mesh);
        }
    }
    private float roundedInset(float localY, float height, float radius) {
        if (radius <= 0.0F) return 0.0F;
        float centerDelta;
        if (localY < radius) {
            centerDelta = localY - radius;
        } else if (localY > height - radius) {
            centerDelta = localY - (height - radius);
        } else {
            return 0.0F;
        }
        return radius - (float) Math.sqrt(Math.max(0.0F, radius * radius - centerDelta * centerDelta));
    }
    private void drawBand(Matrix4f m,Identifier texture,float x0,float y0,float x1,float y1,float x2,float y2,float x3,float y3,
            float u0,float v0,float u1,float v1,float u2,float v2,float u3,float v3,int color) {
        try (vorga.phazeclient.api.system.hud.Render2DState ignored = vorga.phazeclient.api.system.hud.Render2DState.join()) {
            RenderSystem.enableBlend();vorga.phazeclient.api.system.hud.HudCapture.guiBlendFunc();
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);RenderSystem.setShaderTexture(0,texture);
            BufferBuilder b=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
            b.vertex(m,x0,y0,0).texture(u0,v0).color(color);b.vertex(m,x1,y1,0).texture(u1,v1).color(color);
            b.vertex(m,x2,y2,0).texture(u2,v2).color(color);b.vertex(m,x3,y3,0).texture(u3,v3).color(color);
            BufferRenderer.drawWithGlobalProgram(b.end());
        }
    }
    public void drawRoundedTexturedQuad(net.minecraft.client.util.math.MatrixStack pose,Identifier id,float x,float y,float w,float h,float top,float bottom,float radius,float u1,float u2,float v1,float v2,int color) {
        Matrix4f m=pose.peek().getPositionMatrix();
        org.joml.Matrix3x2f affine=new org.joml.Matrix3x2f(m.m00(),m.m01(),m.m10(),m.m11(),m.m30(),m.m31());
        drawRoundedTexturedQuad(affine,id,x,y,w,h,top,bottom,radius,u1,u2,v1,v2,color);
    }
    public void drawTexturedQuad(Matrix4f pose, Identifier texture, float x1, float x2, float y1, float y2,
                                 float u1, float u2, float v1, float v2, int color) {
        BatchedRectangle.flushIfBatching();
        drawBand(pose, texture, x1,y1,x1,y2,x2,y2,x2,y1,u1,v1,u1,v2,u2,v2,u2,v1,
                vorga.phazeclient.api.system.draw.PhazeAlpha.tint(color));
    }
    public void drawTexturedQuad(org.joml.Matrix3x2fc pose,Identifier id,float x1,float x2,float y1,float y2,float u1,float u2,float v1,float v2,int color) {
        drawTexturedQuad(GuiMatrix.mat4(pose),id,x1,x2,y1,y2,u1,u2,v1,v2,color);
    }
}
