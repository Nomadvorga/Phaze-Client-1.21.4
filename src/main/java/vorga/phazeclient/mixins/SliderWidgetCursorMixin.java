package vorga.phazeclient.mixins;

import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetCursorMixin {

    @Inject(method = "onClick(DD)V", at = @At("HEAD"), require = 0)
    private void phaze$cursorOnClick(double mouseX, double mouseY, CallbackInfo ci) {
        if (!Animations.getInstance().isDynamicCursorEnabled()) {
            return;
        }
        CursorManager.beginDrag(CursorManager.SHAPE_HRESIZE);
    }

    @Inject(method = "onRelease(DD)V", at = @At("HEAD"), require = 0)
    private void phaze$cursorOnRelease(double mouseX, double mouseY, CallbackInfo ci) {
        CursorManager.endDrag();
    }

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), require = 0)
    private void phaze$cursorOnScroll(double mouseX, double mouseY,
                                      double horizontal, double vertical,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (!Animations.getInstance().isDynamicCursorEnabled()) {
            return;
        }
        CursorManager.notifyScroll(horizontal != 0.0 ? horizontal : vertical, 0.0);
    }
}
