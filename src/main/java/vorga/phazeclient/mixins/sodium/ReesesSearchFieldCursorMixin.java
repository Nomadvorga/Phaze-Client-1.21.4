package vorga.phazeclient.mixins.sodium;

import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

@Mixin(targets = "me.flashyreese.mods.reeses_sodium_options.client.gui.frame.components.SearchTextFieldComponent", remap = false)
public abstract class ReesesSearchFieldCursorMixin {

    @Inject(method = "method_25394", at = @At("TAIL"), require = 0, remap = false)
    private void phaze$cursorRequestBeam(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        if (((net.caffeinemc.mods.sodium.client.gui.widgets.AbstractWidget) (Object) this).isMouseOver(mouseX, mouseY)) {
            CursorManager.requestBeam();
        }
    }
}
