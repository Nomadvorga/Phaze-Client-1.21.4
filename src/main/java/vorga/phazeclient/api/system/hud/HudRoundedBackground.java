package vorga.phazeclient.api.system.hud;
import net.minecraft.client.gui.DrawContext;
public final class HudRoundedBackground {
    private HudRoundedBackground() { }
    public static void draw(DrawContext context, float x, float y, float width, float height, int color, float radius) {
        HudBlurBackground.drawSolid(context, x, y, width, height, color, 0, 0, radius);
    }
}
