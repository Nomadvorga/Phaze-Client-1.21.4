package vorga.phazeclient.mixins;

import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(SliderWidget.class)
public abstract class ScreenScrollCursorMixin {

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"))
    private void phaze$cursorOnScroll(double mouseX, double mouseY,
                                      double horizontal, double vertical,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (!Animations.getInstance().isDynamicCursorEnabled()) {
            return;
        }
        CursorManager.notifyScroll(horizontal, vertical);
    }
}
