package vorga.phazeclient.mixins;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(Screen.class)
public abstract class ScreenCursorMixin {

    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void phaze$cursorBeginFrame(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        CursorManager.beginFrame();
    }

    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void phaze$cursorEndFrame(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        CursorManager.endFrame(Animations.getInstance().isDynamicCursorEnabled());
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void phaze$cursorOnRemoved(CallbackInfo ci) {
        CursorManager.forceArrow();
    }
}
