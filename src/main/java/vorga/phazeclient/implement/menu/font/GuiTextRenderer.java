package vorga.phazeclient.implement.menu.font;

import net.minecraft.client.util.math.MatrixStack;

public interface GuiTextRenderer {
    record Metrics(float width, float height) {
    }

    Metrics measure(String text);

    void draw(MatrixStack matrices, String text, double x, double top, int color);
}
