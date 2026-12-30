package vorga.phazeclient.implement.features.modules.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

/** The immediate item backend shares resolved models within one HUD capture. */
final class NativeInventoryItems {
    private NativeInventoryItems() { }

    static void draw(DrawContext context, ItemRenderState model, int x, int y) {
        var matrices = context.getMatrices();
        boolean flat = !model.isSideLit();
        matrices.push();
        try {
            matrices.translate(x + 8, y + 8, 150);
            matrices.scale(16, -16, 16);
            if (flat) { context.draw(); DiffuseLighting.disableGuiDepthLighting(); }
            model.render(matrices, vorga.phazeclient.api.system.hud.HudCapture.routeContext(context, context.vertexConsumers), 15728880, OverlayTexture.DEFAULT_UV);
            context.draw();
        } finally {
            if (flat) DiffuseLighting.enableGuiDepthLighting();
            matrices.pop();
        }
    }

    static int overflow(ItemRenderState state) {
        float extent = 8;
        var matrices = new MatrixStack();
        var point = new Vector3f();
        var random = Random.create(42);
        for (int i = 0; i < state.layerCount; i++) {
            var model = state.layers[i].model;
            if (model == null) continue;
            matrices.push();
            try {
                model.getTransformation().getTransformation(ModelTransformationMode.GUI).apply(false, matrices);
                matrices.translate(-.5f, -.5f, -.5f);
                for (int face = -1; face < 6; face++) {
                    random.setSeed(42);
                    for (var quad : model.getQuads(null, face < 0 ? null : Direction.values()[face], random)) {
                        int[] data = quad.getVertexData();
                        int stride = data.length / 4;
                        for (int vertex = 0; vertex < 4; vertex++) {
                            int offset = vertex * stride;
                            point.set(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]),
                                    Float.intBitsToFloat(data[offset + 2]));
                            matrices.peek().getPositionMatrix().transformPosition(point);
                            extent = Math.max(extent, 16 * Math.max(Math.abs(point.x), Math.abs(point.y)));
                        }
                    }
                }
            } finally { matrices.pop(); }
        }
        return Math.max(0, (int) Math.ceil(extent - 8));
    }
}
