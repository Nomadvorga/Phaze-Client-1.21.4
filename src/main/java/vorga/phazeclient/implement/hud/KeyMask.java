package vorga.phazeclient.implement.hud;

import vorga.phazeclient.api.system.hud.HudGui;
import net.minecraft.client.gl.ShaderProgramKey;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

/** One quad per active geometric effect, including at fractional key sizes. */
record KeyMask(Matrix3x2f pose, ScreenRect scissorArea, ScreenRect bounds, float width, float height,
               int shape, int progress, int color) implements HudGui.Element {
    private static final ShaderProgramKey PIPELINE = HudGui.KEY_MASK;

    static void draw(DrawContext context, float w, float h, int shape, float progress, int color) {
        if ((color >>> 24) == 0) return;
        var pose = HudGui.pose(context);
        var box = new ScreenRect(0, 0, (int) Math.ceil(w), (int) Math.ceil(h)).transform(vorga.phazeclient.api.system.hud.HudGui.matrix4(pose));
        var clip = HudGui.clip(context);
        if (clip != null && (box = clip.intersection(box)) == null) return;
        HudGui.submit(context, new KeyMask(pose, clip, box, w, h, shape, Math.round(progress * 32000), color));
    }

    @Override public ShaderProgramKey pipeline() { return PIPELINE; }
    @Override public HudGui.Texture textureSetup() { return HudGui.Texture.empty(); }
    @Override public void setupVertices(VertexConsumer out) {
        vertex(out, 0, 0);
        vertex(out, 0, 1);
        vertex(out, 1, 1);
        vertex(out, 1, 0);
    }

    private void vertex(VertexConsumer out, int x, int y) {
        HudGui.vertex(out, pose, x * width, y * height).color(color).texture(x, y)
                .overlay(Math.round(width * 2), Math.round(height * 2)).light(shape, progress);
    }
}
