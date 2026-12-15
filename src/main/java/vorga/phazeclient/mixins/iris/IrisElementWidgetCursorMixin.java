package vorga.phazeclient.mixins.iris;

import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(targets = {
        "net.irisshaders.iris.gui.element.widget.BooleanElementWidget",
        "net.irisshaders.iris.gui.element.widget.SliderElementWidget",
        "net.irisshaders.iris.gui.element.widget.StringElementWidget",
        "net.irisshaders.iris.gui.element.widget.ProfileElementWidget",
        "net.irisshaders.iris.gui.element.widget.LinkElementWidget",
        "net.irisshaders.iris.gui.element.widget.CommentedElementWidget",
        "net.irisshaders.iris.gui.element.widget.BaseOptionElementWidget"
}, remap = false)
public abstract class IrisElementWidgetCursorMixin {

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void phaze$cursorRequestHand(DrawContext context, int mouseX, int mouseY, float delta, boolean hovered, CallbackInfo ci) {
        if (!Animations.getInstance().isDynamicCursorEnabled()) {
            return;
        }
        if (hovered) {
            CursorManager.requestHand();
        }
    }
}
