package vorga.phazeclient.mixins;

import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetCursorMixin {

    @Inject(method = "onClick(DD)V", at = @At("HEAD"), require = 0)
    private void phaze$cursorOnClick(double mouseX, double mouseY, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        CursorManager.beginDrag(CursorManager.SHAPE_HRESIZE);
    }

    @Inject(method = "onRelease(DD)V", at = @At("HEAD"), require = 0)
    private void phaze$cursorOnRelease(double mouseX, double mouseY, CallbackInfo ci) {
        CursorManager.endDrag();
    }


}
