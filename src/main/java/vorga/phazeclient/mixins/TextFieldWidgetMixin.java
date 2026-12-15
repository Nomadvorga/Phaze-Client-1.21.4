package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.other.Animations;
import vorga.phazeclient.implement.features.modules.other.StreamerMode;

@Mixin(TextFieldWidget.class)
public abstract class TextFieldWidgetMixin {

    @Shadow private String text;
    @Unique
    private String phaze$savedText = null;

    @Inject(method = "renderWidget", at = @At("HEAD"))
    private void phaze$maskPasswordHead(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    }

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void phaze$maskPasswordTail(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    }

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void phaze$cursorRequestBeam(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!Animations.getInstance().isDynamicCursorEnabled()) {
            return;
        }
        TextFieldWidget self = (TextFieldWidget) (Object) this;
        if (!self.visible || !self.active) {
            return;
        }
        int x = self.getX();
        int y = self.getY();
        int w = self.getWidth();
        int h = self.getHeight();
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
            CursorManager.requestBeam();
        }
    }
}
