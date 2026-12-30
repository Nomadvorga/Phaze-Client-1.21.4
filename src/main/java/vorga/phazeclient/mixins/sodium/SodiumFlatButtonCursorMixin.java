package vorga.phazeclient.mixins.sodium;

import net.caffeinemc.mods.sodium.client.gui.widgets.AbstractWidget;
import net.caffeinemc.mods.sodium.client.gui.widgets.FlatButtonWidget;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

@Mixin(FlatButtonWidget.class)
public abstract class SodiumFlatButtonCursorMixin {

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void phaze$cursorRequestHand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        FlatButtonWidget self = (FlatButtonWidget) (Object) this;
        if (self.isMouseOver(mouseX, mouseY)) {
            CursorManager.requestHand();
        }
    }
}
