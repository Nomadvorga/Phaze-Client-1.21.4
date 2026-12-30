package vorga.phazeclient.implement.menu.components.implement.other;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.util.Identifier;
import vorga.phazeclient.api.system.hud.HudRoundedContour;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.implement.menu.MenuStyle;

final class WaypointDimensionIcon {
    static final float SIZE = 9.0F;
    private static final float RADIUS = 1.8F;
    private static final Identifier GRASS_SIDE = Identifier.ofVanilla("block/grass_block_side");
    private static final Identifier GRASS_OVERLAY = Identifier.ofVanilla("block/grass_block_side_overlay");
    private static final Identifier NETHERRACK = Identifier.ofVanilla("block/netherrack");
    private static final Identifier END_STONE = Identifier.ofVanilla("block/end_stone");

    private WaypointDimensionIcon() {}

    static void draw(DrawContext context, String value, float iconX, float iconY, float opacity) {
        MinecraftClient client = MinecraftClient.getInstance();
        SpriteAtlasTexture atlas = client.getBakedModelManager().getAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        Identifier texture = switch (value) {
            case "minecraft:the_nether" -> NETHERRACK;
            case "minecraft:the_end" -> END_STONE;
            default -> GRASS_SIDE;
        };
        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        float scale = (float) client.getWindow().getScaleFactor();
        HudRoundedContour contour = HudRoundedContour.get(SIZE, SIZE,
                RADIUS, (float) Math.hypot(matrix.m00(), matrix.m01()) * scale,
                (float) Math.hypot(matrix.m10(), matrix.m11()) * scale);
        BatchedRectangle.flushIfBatching();
        GuiBatch.use(context);
        Identifier textures = SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
        dimensionSprite(context, atlas.getSprite(texture), textures, contour, iconX, iconY,
                MenuStyle.withAlpha(0xFFFFFFFF, opacity));
        if (texture.equals(GRASS_SIDE)) {
            int tint = client.getBlockColors().getColor(Blocks.GRASS_BLOCK.getDefaultState(), null, null, 0);
            dimensionSprite(context, atlas.getSprite(GRASS_OVERLAY), textures, contour, iconX, iconY,
                    MenuStyle.withAlpha(tint | 0xFF000000, opacity));
        }
    }

    private static void dimensionSprite(DrawContext context, Sprite sprite, Identifier textures,
                                        HudRoundedContour contour, float x, float y, int color) {
        context.draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.setShaderTexture(0, textures);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        new DimensionSpriteState(new Matrix4f(context.getMatrices().peek().getPositionMatrix()),
                sprite, contour, x, y, color).setupVertices(buffer);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private record DimensionSpriteState(Matrix4f pose, Sprite sprite, HudRoundedContour contour,
                                         float x, float y, int color) {
        public void setupVertices(VertexConsumer vertices) {
            int clear = color & 0x00FFFFFF;
            for (int i = 0; i < contour.points() - 1; i++) {
                float x0 = contour.innerX(i), x1 = contour.innerX(i + 1);
                float y0 = contour.innerY(i), y1 = contour.innerY(i + 1);
                float ox0 = contour.outerX(i), ox1 = contour.outerX(i + 1);
                float oy0 = contour.outerY(i), oy1 = contour.outerY(i + 1);
                vertex(vertices, x0, y0, color);
                vertex(vertices, x0, contour.height - y0, color);
                vertex(vertices, x1, contour.height - y1, color);
                vertex(vertices, x1, y1, color);
                vertex(vertices, x0, y0, color);
                vertex(vertices, x1, y1, color);
                vertex(vertices, ox1, oy1, clear);
                vertex(vertices, ox0, oy0, clear);
                vertex(vertices, x1, contour.height - y1, color);
                vertex(vertices, x0, contour.height - y0, color);
                vertex(vertices, ox0, contour.height - oy0, clear);
                vertex(vertices, ox1, contour.height - oy1, clear);
                if (i == 0 || i == contour.points() - 2) {
                    int edge = i == 0 ? i : i + 1;
                    float edgeX = contour.innerX(edge), edgeY = contour.innerY(edge);
                    float outerX = contour.outerX(edge);
                    boolean left = i == 0;
                    float firstX = left ? outerX : edgeX, secondX = left ? edgeX : outerX;
                    int firstColor = left ? clear : color, secondColor = left ? color : clear;
                    vertex(vertices, firstX, edgeY, firstColor);
                    vertex(vertices, firstX, contour.height - edgeY, firstColor);
                    vertex(vertices, secondX, contour.height - edgeY, secondColor);
                    vertex(vertices, secondX, edgeY, secondColor);
                }
            }
        }

        private void vertex(VertexConsumer vertices, float localX, float localY, int tint) {
            float u = Math.max(0.0F, Math.min(1.0F, localX / SIZE));
            float v = Math.max(0.0F, Math.min(1.0F, localY / SIZE));
            vertices.vertex(pose, x + localX, y + localY, 0.0F)
                    .texture(sprite.getMinU() + (sprite.getMaxU() - sprite.getMinU()) * u,
                            sprite.getMinV() + (sprite.getMaxV() - sprite.getMinV()) * v).color(tint);
        }
    }
}
