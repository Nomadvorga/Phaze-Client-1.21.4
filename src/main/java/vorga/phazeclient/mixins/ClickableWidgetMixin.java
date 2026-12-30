package vorga.phazeclient.mixins;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

@Mixin(ClickableWidget.class)
public abstract class ClickableWidgetMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void phaze$cursorRequestHand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        ClickableWidget self = (ClickableWidget) (Object) this;
        if (!self.visible) {
            return;
        }
        int x = self.getX();
        int y = self.getY();
        int w = self.getWidth();
        int h = self.getHeight();
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        if (!over) {
            return;
        }
        if (!self.active) {
            CursorManager.requestNotAllowed();
            return;
        }
        if (self instanceof TextFieldWidget) {
            CursorManager.requestBeam();
            return;
        }
        CursorManager.requestHand();
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"))
    private void phaze$cursorOnDrag(double mouseX, double mouseY,
                                    int button, double deltaX, double deltaY,
                                    CallbackInfoReturnable<Boolean> cir) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        ClickableWidget self = (ClickableWidget) (Object) this;
        if (self instanceof SliderWidget) {
            return;
        }
        if (!phaze$looksLikeSlider(self)) {
            return;
        }
        CursorManager.notifyScroll(1.0, 0.0);
    }

    private static boolean phaze$looksLikeSlider(ClickableWidget w) {
        String n = w.getClass().getSimpleName();
        if (n == null || n.isEmpty()) {
            return false;
        }
        String lc = n.toLowerCase(java.util.Locale.ROOT);
        return lc.contains("slider")
                || lc.contains("range")
                || lc.contains("bar");
    }
}
