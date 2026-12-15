package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(ClickableWidget.class)
public abstract class ClickableWidgetDragSelectMixin {

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void phaze$dragSelect(double mouseX, double mouseY, int button,
                                  double deltaX, double deltaY,
                                  CallbackInfoReturnable<Boolean> cir) {
        if (button != 0) return;
        if (!Animations.getInstance().isComfortableTextSelectionEnabled()) return;

        Object self = this;
        if (!(self instanceof TextFieldWidget tf)) return;
        if (!tf.active || !tf.visible) return;
        if (!tf.isFocused()) tf.setFocused(true);

        int x = tf.getX();
        int relX = MathHelper.floor(mouseX) - x;
        int outerW = tf.getWidth();
        int innerW = tf.getInnerWidth();
        int inset = (outerW - innerW) / 2;
        if (inset > 0) {
            relX -= inset;
        }
        if (relX < 0) relX = 0;

        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        if (tr == null) return;

        String text = tf.getText();
        if (text == null) text = "";

        int idx = 0;
        int best = 0;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i <= text.length(); i++) {
            int w = tr.getWidth(text.substring(0, i));
            int dist = Math.abs(w - relX);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
            if (w > relX + 4) break;
            idx = i;
        }
        int chosen = bestDist < Integer.MAX_VALUE ? best : idx;
        tf.setSelectionStart(chosen);
        cir.setReturnValue(true);
    }
}
