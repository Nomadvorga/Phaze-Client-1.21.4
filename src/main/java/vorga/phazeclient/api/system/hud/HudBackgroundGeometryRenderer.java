package vorga.phazeclient.api.system.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

public final class HudBackgroundGeometryRenderer {
    private HudBackgroundGeometryRenderer() {}

    public static void solidRounded(DrawContext context, float x, float y, float width, float height, int color, float radius) {
        if (width <= 0 || height <= 0) return;
        if (radius <= 0.01F) {
            quad(context, x, y, x + width, y + height, color, color, color, color);
            return;
        }
        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        VertexConsumer vertices = vorga.phazeclient.api.system.hud.HudCapture.routeContext(context, context.vertexConsumers).getBuffer(RenderLayer.getGui());
        float scale = windowScale();
        HudRoundedContour mesh = HudRoundedContour.get(width, height, radius,
                Math.abs(matrix.m00()) * scale, Math.abs(matrix.m11()) * scale);
        for (int i = 0; i < mesh.points() - 1; i++) {
            float x0 = mesh.innerX(i), x1 = mesh.innerX(i + 1);
            float y0 = mesh.innerY(i), y1 = mesh.innerY(i + 1);
            column(vertices, matrix, x, y, mesh.height, x0, x1, y0, y1, color, color, color, color);
            edge(vertices, matrix, x, y, x0, y0, x1, y1,
                    mesh.outerX(i), mesh.outerY(i), mesh.outerX(i + 1), mesh.outerY(i + 1), color, color);
            edge(vertices, matrix, x, y, x1, mesh.height - y1, x0, mesh.height - y0,
                    mesh.outerX(i + 1), mesh.height - mesh.outerY(i + 1), mesh.outerX(i), mesh.height - mesh.outerY(i), color, color);
            if (i == 0) edge(vertices, matrix, x, y, x0, mesh.height - y0, x0, y0,
                    mesh.outerX(i), mesh.height - y0, mesh.outerX(i), y0, color, color);
            if (i == mesh.points() - 2) edge(vertices, matrix, x, y, x1, y1, x1, mesh.height - y1,
                    mesh.outerX(i + 1), y1, mesh.outerX(i + 1), mesh.height - y1, color, color);
        }
    }

    private static void column(VertexConsumer v, Matrix4f m, float x, float y, float height,
                               float x0, float x1, float y0, float y1, int tl, int bl, int br, int tr) {
        vertex(v, m, x + x0, y + y0, tl); vertex(v, m, x + x0, y + height - y0, bl);
        vertex(v, m, x + x1, y + height - y1, br); vertex(v, m, x + x1, y + y1, tr);
    }

    private static void edge(VertexConsumer v, Matrix4f m, float x, float y,
                             float ax, float ay, float bx, float by, float ox, float oy, float px, float py, int a, int b) {
        vertex(v, m, x + ax, y + ay, a); vertex(v, m, x + bx, y + by, b);
        vertex(v, m, x + px, y + py, b & 0x00FFFFFF); vertex(v, m, x + ox, y + oy, a & 0x00FFFFFF);
    }

    public static void quad(DrawContext context, float left, float top, float right, float bottom, int tl, int bl, int br, int tr) {
        if (right <= left || bottom <= top) return;
        quad(vorga.phazeclient.api.system.hud.HudCapture.routeContext(context, context.vertexConsumers).getBuffer(RenderLayer.getGui()), context.getMatrices().peek().getPositionMatrix(),
                left, top, right, bottom, tl, bl, br, tr);
    }

    private static void quad(VertexConsumer v, Matrix4f m, float left, float top, float right, float bottom, int tl, int bl, int br, int tr) {
        if (right <= left || bottom <= top) return;
        vertex(v, m, left, top, tl); vertex(v, m, left, bottom, bl);
        vertex(v, m, right, bottom, br); vertex(v, m, right, top, tr);
    }

    private static void vertex(VertexConsumer v, Matrix4f m, float x, float y, int color) {
        v.vertex(m, x, y, 0.0F).color(color);
    }

    private static float windowScale() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null || client.getWindow() == null ? 1.0F : Math.max(1.0F, (float) client.getWindow().getScaleFactor());
    }
}
