package vorga.phazeclient.util.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Util;

import java.util.OptionalDouble;
import java.util.function.Function;

public final class PhazeRenderLayers {

    private static final RenderLayer HITBOX_FILL = RenderLayer.of(
            "phaze_hitbox_fill",
            VertexFormats.POSITION_COLOR,
            VertexFormat.DrawMode.QUADS,
            1536,
            RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.POSITION_COLOR_PROGRAM)
                    .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING)
                    .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                    .target(RenderPhase.ITEM_ENTITY_TARGET)
                    .writeMaskState(RenderPhase.COLOR_MASK)
                    .depthTest(RenderPhase.LEQUAL_DEPTH_TEST)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .build(false)
    );

    private static final Function<Float, RenderLayer> THICK_LINES = Util.memoize(
            (Function<Float, RenderLayer>) (width -> RenderLayer.of(
                    "phaze_thick_lines_" + width,
                    VertexFormats.LINES,
                    VertexFormat.DrawMode.LINES,
                    1536,
                    RenderLayer.MultiPhaseParameters.builder()
                            .program(RenderPhase.LINES_PROGRAM)
                            .lineWidth(new RenderPhase.LineWidth(OptionalDouble.of(width)))
                            .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING)
                            .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                            .target(RenderPhase.ITEM_ENTITY_TARGET)
                            .writeMaskState(RenderPhase.ALL_MASK)
                            .cull(RenderPhase.DISABLE_CULLING)
                            .build(false)
            ))
    );

    private static RenderLayer colorLayer(String name, VertexFormat.DrawMode mode, boolean additive) {
        return RenderLayer.of(name, VertexFormats.POSITION_COLOR, mode, 1536,
                RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.POSITION_COLOR_PROGRAM)
                        .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING)
                        .transparency(additive ? RenderPhase.LIGHTNING_TRANSPARENCY : RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .writeMaskState(RenderPhase.COLOR_MASK)
                        .depthTest(RenderPhase.LEQUAL_DEPTH_TEST)
                        .cull(RenderPhase.DISABLE_CULLING).build(false));
    }
    private static final RenderLayer BLOCK_FILL = colorLayer("phaze_block_fill", VertexFormat.DrawMode.QUADS, false);
    private static final RenderLayer TRIANGLES = colorLayer("phaze_world_triangles", VertexFormat.DrawMode.TRIANGLES, true);
    private static final Function<net.minecraft.util.Identifier, RenderLayer> TEXTURED = Util.memoize(texture ->
            RenderLayer.of("phaze_world_textured_" + texture, VertexFormats.POSITION_TEXTURE_COLOR,
                    VertexFormat.DrawMode.QUADS, 1536, RenderLayer.MultiPhaseParameters.builder()
                            .program(RenderPhase.POSITION_TEXTURE_COLOR_PROGRAM)
                            .texture(new RenderPhase.Texture(texture, net.minecraft.util.TriState.FALSE, false))
                            .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING)
                            .transparency(RenderPhase.LIGHTNING_TRANSPARENCY)
                            .writeMaskState(RenderPhase.COLOR_MASK)
                            .depthTest(RenderPhase.LEQUAL_DEPTH_TEST)
                            .cull(RenderPhase.DISABLE_CULLING).build(false)));

    private PhazeRenderLayers() {}
    public static RenderLayer getBlockFill() { return BLOCK_FILL; }
    public static RenderLayer getTriangles() { return TRIANGLES; }
    public static RenderLayer getTextured(net.minecraft.util.Identifier texture) { return TEXTURED.apply(texture); }

    public static RenderLayer getHitboxFill() {
        return HITBOX_FILL;
    }

    public static RenderLayer getThickLines(float width) {
        return THICK_LINES.apply(width);
    }
}
